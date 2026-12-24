package com.malfreyt.alexandre.hamigo

import android.app.Instrumentation
import android.content.ContentUris
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.malfreyt.alexandre.hamigo.platform.DailyReminder
import com.malfreyt.alexandre.hamigo.platform.ProgressSyncScheduler
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.time.*
import android.app.NotificationManager
import org.json.JSONObject
import com.malfreyt.alexandre.hamigo.platform.WrappedNotice

/** Local learning and notification fixtures, on an isolated emulator only. */
@RunWith(AndroidJUnit4::class)
class WrappedInstrumentedTest {
    @get:Rule val ui=createEmptyComposeRule()
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private val context get()=instrumentation.targetContext
    private val saved=linkedMapOf<String,Map<String,Any?>>()
    private var scenario:ActivityScenario<MainActivity>?=null

    @Before fun isolateEmulatorPreferences() {
        check(Build.HARDWARE in listOf("ranchu","goldfish")) {"Emulator-only fixture"}
        // Back up values in RAM only. Never export accounts or credentials into test output.
        for(name in listOf("wrapped_notices","hamigo","hamigo_social","hamigo_secure","hamigo_pending_oauth","hamigo_diagnostics")) {
            val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
            saved[name]=prefs.all.toMap()
            check(prefs.edit().clear().commit())
        }
        check(context.getSharedPreferences("hamigo",Context.MODE_PRIVATE).edit()
            .putBoolean("welcomed",true).putBoolean("autoSync",false).putBoolean("reminderEnabled",false)
            .putString("name","Station démo").putInt("hamigoTourStep",-1).putInt("hamigoTourVersion",2).commit())
        ProgressSyncScheduler.cancel(context)
    }
    @After fun restoreEmulatorPreferences() {
        scenario?.close();scenario=null
        context.getSystemService(NotificationManager::class.java).cancel(WrappedNotice.ID)
        saved.forEach {(name,values)->
            val edit=context.getSharedPreferences(name,Context.MODE_PRIVATE).edit().clear()
            values.forEach {(key,value)->when(value) {
                is String->edit.putString(key,value)
                is Boolean->edit.putBoolean(key,value)
                is Int->edit.putInt(key,value)
                is Long->edit.putLong(key,value)
                is Float->edit.putFloat(key,value)
                is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())
            }}
            check(edit.commit())
        }
        DailyReminder.schedule(context)
        ProgressSyncScheduler.schedule(context)
    }
    private fun capture(name:String) {
        ui.awaitForegroundFrames()
        val file=File(context.getExternalFilesDir(null),"wrapped-v5/"+name+".png")
        file.parentFile!!.mkdirs()
        val bitmap=requireNotNull(instrumentation.uiAutomation.takeScreenshot()) {"No screenshot returned for foreground window"}
        try {file.outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}} finally {bitmap.recycle()}
    }

    @Test fun datedEventsUseStudyDaysAndDoNotRepayAnswers() {
        val zone=ZoneId.of("Europe/Paris")
        fun progress(time:String)=Progress(context,false,Clock.fixed(Instant.parse(time),zone))
        progress("2026-12-31T23:55:00Z").answer("a",true)
        progress("2027-01-01T01:59:00Z").answer("a",false)
        progress("2027-01-01T02:00:00Z").answer("b",false)
        progress("2027-01-02T03:00:00Z").answer("c",true)
        val state=JSONObject(progress("2027-01-05T00:00:00Z").prefs.getString("progress",null)!!)
        val last=Wrapped.read(state,Instant.parse("2027-01-01T01:59:30Z"),zone)
        assertEquals(2,last.answers)
        assertEquals(1,last.correct)
        assertEquals(3L,last.xp)
        val next=Wrapped.read(state,Instant.parse("2027-12-10T00:00:00Z"),zone)
        assertEquals(4L,next.xp)
        assertEquals(2,next.run)
        assertEquals(LocalDate.of(2027,1,2),next.peak)
        assertEquals(2,next.answers)
        assertTrue(Wrapped.read(JSONObject().put("answers",10),Instant.now(),zone).incomplete)
    }

    private fun edgeTap(fraction: Float) {
        ui.onNodeWithTag("wrapped-player").performTouchInput { click(percentOffset(fraction, .48f)) }
        ui.waitForIdle()
    }

    private fun transition(medal: Boolean = false) {
        val player=ui.onNodeWithTag("wrapped-player")
        fun controls() = listOf("wrapped-next", "wrapped-progress").map {
            ui.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot
        }
        val original = controls()
        player.performTouchInput {
            down(percentOffset(.95f,.48f))
            moveTo(percentOffset(.48f,.48f),320)
        }
        try {
            capture(if (medal) "medal-swipe" else "mid-swipe")
            assertEquals(original, controls())
            if (medal) return
            val file=File(context.getExternalFilesDir(null),"wrapped-v5/mid-swipe.png")
            val bmp=BitmapFactory.decodeFile(file.path)
            try {
                val seam=(bmp.width*4/10..bmp.width*6/10).first {
                    bmp.getPixel(it,bmp.height/20)==WrappedArtwork.mint
                }
                // The stationary next button changes colour at the very same x as the background.
                val buttonY = (original.first().top + original.first().height*.22f).toInt()
                assertEquals(WrappedArtwork.yellow,bmp.getPixel(seam-6,buttonY))
                assertEquals(WrappedArtwork.pink,bmp.getPixel(seam+6,buttonY))
                for (y in listOf(.05f,.52f,.98f)) {
                    // The two backgrounds span the system insets as well as the story body.
                    val row=(bmp.height*y).toInt()
                    assertEquals(WrappedArtwork.dark,bmp.getPixel(seam-6,row))
                    assertEquals(WrappedArtwork.mint,bmp.getPixel(seam+6,row))
                }
            } finally { bmp.recycle() }
        } finally {
            player.performTouchInput { moveTo(percentOffset(.94f,.48f),400); up() }
            ui.waitForIdle()
        }
    }

    private fun gallery(): Set<Uri> {
        val collection=MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        return buildSet {
            context.contentResolver.query(collection,arrayOf("_id"),"_display_name LIKE ?",
                arrayOf("Hamigo-Wrapped-%"),null)!!.use { rows ->
                while(rows.moveToNext()) add(ContentUris.withAppendedId(collection,rows.getLong(0)))
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyExport(all:Boolean, count:Int) {
        val intents=java.util.concurrent.CopyOnWriteArrayList<Intent>()
        val monitor=object:Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent:Intent):Instrumentation.ActivityResult? {
                if(intent.action!=Intent.ACTION_CHOOSER) return null
                intents+=intent
                return Instrumentation.ActivityResult(android.app.Activity.RESULT_CANCELED,null)
            }
        }
        instrumentation.addMonitor(monitor)
        val before=gallery()
        try {
            ui.onNodeWithContentDescription("Partager cette image").performClick()
            ui.waitUntil(20_000){intents.size==1}
            val send=intents.single().getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
            assertEquals(Intent.ACTION_SEND,send.action)
            assertEquals("image/png",send.type)
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            val shared=send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
            assertEquals(context.packageName+".files",shared.authority)
            val content=context.contentResolver
            val bytes=content.openInputStream(shared)!!.use { it.readBytes() }
            assertEquals(before,gallery())
            if(all) ui.onNodeWithTag("wrapped-save-all").performClick()
            else ui.onNodeWithContentDescription("Enregistrer cette image").performClick()
            ui.waitUntil(35_000) { (gallery()-before).size==count }
            var matches=false
            (gallery()-before).sortedBy { it.lastPathSegment?.toLong() }.forEachIndexed { index, uri ->
                val saved=content.openInputStream(uri)!!.use { it.readBytes() }
                val options=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                BitmapFactory.decodeByteArray(saved,0,saved.size,options)
                assertEquals(1080,options.outWidth)
                assertEquals(1920,options.outHeight)
                assertEquals("image/png",options.outMimeType)
                val image=BitmapFactory.decodeByteArray(saved,0,saved.size)
                try {
                    // A valid 1080 × 1920 image can still contain a tiny drawing in a corner.
                    val bg=image.getPixel(0,0)
                    val content=(0 until image.width step 10).flatMap { x ->
                        (200 until 1750 step 10).filter { y -> image.getPixel(x,y)!=bg }.map { y -> x to y }
                    }
                    assertTrue(content.maxOf {it.first}-content.minOf {it.first}>730)
                    assertTrue(content.maxOf {it.second}-content.minOf {it.second}>900)
                } finally {image.recycle()}
                if (saved.contentEquals(bytes)) matches=true
                if (all) File(context.getExternalFilesDir(null),"wrapped-v5/export-$index.png").writeBytes(saved)
            }
            assertTrue("Shared image must also be in the gallery",matches)
        } finally {
            instrumentation.removeMonitor(monitor)
            (gallery()-before).forEach { context.contentResolver.delete(it,null,null) }
        }
    }

    private fun player(count:Int, name:String) {
        Assume.assumeTrue(LocalDate.now().monthValue==12)
        val zone=ZoneId.systemDefault()
        val year=LocalDate.now().year
        // Construct a single local ledger without repeatedly reparsing and saving all past answers.
        val state=JSONObject()
        val days=JSONObject()
        var xp=0
        var correct=0
        repeat(count) { n ->
            val date=LocalDate.of(year,3,1).plusDays((n/5).toLong())
            val day=date.toString()
            val at=date.atTime(12,0).atZone(zone).toInstant().toEpochMilli()
            val right=if(n%5==4) 0 else 1
            val gain=if(right==1) 3 else 1
            com.malfreyt.alexandre.hamigo.platform.CloudProgress.recordEvent(state,day,gain,
                answers=1,correct=right,awardKey="answer3:test-$n:$day",at=at)
            days.put(day,days.optInt(day)+gain)
            xp+=gain
            correct+=right
        }
        state.put("dailyXp",days).put("xp",xp).put("answers",count).put("correct",correct)
        check(context.getSharedPreferences("hamigo",0).edit().putString("progress",state.toString()).commit())
        val active=ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)).also { scenario=it }
        lateinit var model:AppModel
        active.onActivity { model=ViewModelProvider(it)[AppModel::class.java] }
        ui.waitUntil(60_000) {model.content!=null}
        ui.prepareTestWindow()
        active.onActivity { model.navigateTab("profile") }
        val before=model.progress.totalAnswers
        ui.onNodeWithTag("wrapped-banner").assertIsDisplayed()
        capture("$name-profile")
        val cues = java.util.concurrent.CopyOnWriteArrayList<FeedbackCue>()
        val started = java.util.concurrent.CopyOnWriteArrayList<FeedbackCue>()
        if (count == 120) {
            ui.waitUntil(5_000) { model.interactionFeedback.soundsReady }
            ui.runOnIdle {
                model.interactionFeedback.observer = { cue, playing, _ ->
                    if (cue.name.startsWith("WRAPPED_")) {
                        cues += cue
                        if (playing) started += cue
                    }
                }
            }
        }
        ui.onNodeWithTag("wrapped-banner").performClick()
        ui.waitUntil(30_000) {ui.onAllNodesWithTag("wrapped-player").fetchSemanticsNodes().isNotEmpty()}
        val size=when(count){0->5;1->6;else->7}
        ui.onNodeWithText("Passer").assertDoesNotExist()
        ui.onNodeWithContentDescription("Lecture automatique").assertDoesNotExist()
        ui.onNodeWithContentDescription("Précédent").assertDoesNotExist()
        ui.onNodeWithText("1 / $size").assertDoesNotExist()
        val footer = ui.onNodeWithTag("wrapped-next").fetchSemanticsNode().boundsInRoot
        repeat(size) { i ->
            ui.onNodeWithTag("wrapped-page-$i").assertIsDisplayed()
            assertEquals(footer, ui.onNodeWithTag("wrapped-next").fetchSemanticsNode().boundsInRoot)
            capture("$name-$i")
            if (count==120 && (i==0 || i==size-2)) transition(medal=i!=0)
            if(count==120 && Build.VERSION.SDK_INT>=29) {
                if(i==1 || i==size-1) {
                    verifyExport(false,1)
                    Thread.sleep(2500) // Allow the gallery confirmation to leave the next screenshot.
                }
                if(i==size-1) verifyExport(true,size)
            }
            if (i==0) {
                edgeTap(.05f)
                edgeTap(.50f)
                ui.onNodeWithTag("wrapped-page-0").assertIsDisplayed()
            }
            if (i == size-1) {
                edgeTap(.95f)
                ui.onNodeWithText("Rejouer").assertExists()
                ui.onNodeWithContentDescription("Ton style radio", substring=true).assertExists()
            }
            if (i == size-2) {
                ui.onNodeWithText("Mon récap").assertExists()
                ui.onNodeWithTag("wrapped-save-all").assertDoesNotExist()
                ui.onNodeWithContentDescription("Ton style radio", substring=true).assertExists()
            }
            if (count == 120 && i == size-3 && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                ui.mainClock.autoAdvance = false
                try {
                    ui.onNodeWithTag("wrapped-next").performClick()
                    ui.mainClock.advanceTimeUntil(3000) {
                        started.lastOrNull() == FeedbackCue.WRAPPED_AWARD || cues.lastOrNull() == FeedbackCue.WRAPPED_AWARD
                    }
                    ui.mainClock.advanceTimeBy(130)
                    capture("reveal-start")
                    ui.mainClock.advanceTimeBy(850)
                    capture("reveal-heat")
                    ui.mainClock.advanceTimeBy(315)
                    capture("reveal-burst")
                    ui.mainClock.advanceTimeBy(405)
                    capture("reveal-mid")
                } finally {
                    ui.mainClock.autoAdvance = true
                }
            } else if (i == 1) edgeTap(.95f) else ui.onNodeWithTag("wrapped-next").performClick()
            ui.waitForIdle()
        }
        ui.onNodeWithTag("wrapped-page-0").assertIsDisplayed()
        if (count == 120) assertEquals(listOf(
            FeedbackCue.WRAPPED_OPEN, FeedbackCue.WRAPPED_TAPE, FeedbackCue.WRAPPED_DIAL,
            FeedbackCue.WRAPPED_PAPER, FeedbackCue.WRAPPED_TICKET, FeedbackCue.WRAPPED_AWARD,
            FeedbackCue.WRAPPED_OPEN, FeedbackCue.WRAPPED_OPEN
        ), cues)
        if (count == 120) {
            val volume = context.getSystemService(android.media.AudioManager::class.java)
                .getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            assertEquals("SoundPool playback at media volume $volume", if (volume > 0) cues else emptyList<FeedbackCue>(), started)
        }
        edgeTap(.95f)
        ui.onNodeWithTag("wrapped-page-1").assertIsDisplayed()
        edgeTap(.05f)
        ui.onNodeWithTag("wrapped-page-0").assertIsDisplayed()
        ui.onNodeWithContentDescription("Fermer").performClick()
        ui.onNodeWithTag("wrapped-banner").assertIsDisplayed()
        assertEquals(before,model.progress.totalAnswers)
        if (count==1) {
            val manager=context.getSystemService(NotificationManager::class.java)
            val notice=manager.activeNotifications.firstOrNull { it.id==WrappedNotice.ID }
            if (manager.areNotificationsEnabled() && manager.currentInterruptionFilter==NotificationManager.INTERRUPTION_FILTER_ALL) {
                active.onActivity { model.navigateTab("path") }
                requireNotNull(notice).notification.contentIntent.send()
                ui.waitUntil(10_000) {ui.onAllNodesWithTag("wrapped-player").fetchSemanticsNodes().isNotEmpty()}
                ui.onNodeWithTag("wrapped-page-0").assertIsDisplayed()
                ui.onNodeWithTag("wrapped-player").performTouchInput { swipeLeft() }
                ui.onNodeWithTag("wrapped-page-1").assertIsDisplayed()
                ui.onNodeWithContentDescription("Fermer").performClick()
                assertEquals("profile",model.route)
            }
        }
    }
    @Test fun dismissHomeForOneDecemberOnly() {
        Assume.assumeTrue(LocalDate.now().monthValue == 12)
        val year = LocalDate.now().year
        fun start(): AppModel {
            val active = ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)).also { scenario = it }
            lateinit var model: AppModel
            active.onActivity { model = ViewModelProvider(it)[AppModel::class.java] }
            ui.waitUntil(60_000) { model.content != null && model.interactionFeedback.soundsReady }
            ui.prepareTestWindow()
            ui.onNodeWithTag("path-list").assertIsDisplayed()
            return model
        }
        val model = start()
        val events = java.util.concurrent.CopyOnWriteArrayList<Pair<FeedbackCue, Boolean>>()
        ui.runOnIdle {
            model.interactionFeedback.observer = { cue, audible, _ -> events += cue to audible }
        }
        val banner = ui.onNodeWithTag("wrapped-banner")
        val dismiss = ui.onNodeWithTag("wrapped-dismiss")
        dismiss.assertIsDisplayed()
        capture("home")
        banner.performClick()
        ui.waitUntil(10_000) { ui.onAllNodesWithTag("wrapped-player").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("wrapped-page-0").assertIsDisplayed()
        assertEquals(listOf(FeedbackCue.WRAPPED_OPEN), events.map { it.first })
        ui.runOnIdle { model.progress.prefs.edit().putBoolean(FeedbackPreferences.SOUND, false).apply() }
        ui.waitUntil(5_000) { !model.interactionFeedback.settings.sound }
        ui.onNodeWithTag("wrapped-player").performTouchInput { swipeLeft() }
        ui.onNodeWithTag("wrapped-page-1").assertIsDisplayed()
        assertEquals(FeedbackCue.WRAPPED_TAPE to false, events.last())
        ui.onNodeWithContentDescription("Fermer").performClick()
        assertEquals("path", model.route)
        dismiss.assertIsDisplayed().performClick()
        banner.assertDoesNotExist()
        ui.onNodeWithTag("wrapped-player").assertDoesNotExist()
        ui.onNodeWithTag("path-start-next").assertIsDisplayed()
        Thread.sleep(950)
        capture("home-dismissed")
        scenario!!.close()
        val restored = start()
        banner.assertDoesNotExist()
        assertTrue(restored.wrappedHomeDismissed(year))
        assertFalse(restored.wrappedHomeDismissed(year + 1))
        ui.runOnIdle { restored.wrappedSeason = year + 1 }
        banner.assertIsDisplayed()
        ui.onNodeWithContentDescription("Masquer Hamigo Wrapped sur l’accueil pour ${year + 1}").assertExists()
        ui.runOnIdle { restored.wrappedSeason = year }
        banner.assertDoesNotExist()
        ui.runOnIdle { restored.navigateTab("profile") }
        dismiss.assertDoesNotExist()
        banner.assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { ui.onAllNodesWithTag("wrapped-player").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription("Fermer").performClick()
        assertEquals("profile", restored.route)
    }

    @Test fun oneAnswer()=player(1,"single")
    @Test fun noAnswers()=player(0,"quiet")
    @Test fun busyYear()=player(120,"busy")

    @Test fun systemNotification() {
        val manager=context.getSystemService(NotificationManager::class.java)
        val year=LocalDate.now().year
        val now=ZonedDateTime.now().withMonth(12)
        val markers=context.getSharedPreferences("wrapped_notices",0)
        fun notices()=manager.activeNotifications.filter {it.id==WrappedNotice.ID}
        manager.cancel(WrappedNotice.ID)
        WrappedNotice.check(context,now.withDayOfMonth(1).withMonth(11))
        assertFalse(markers.contains("posted-$year"))
        WrappedNotice.check(context,now)
        if (!manager.areNotificationsEnabled() || manager.currentInterruptionFilter!=NotificationManager.INTERRUPTION_FILTER_ALL) {
            assertFalse(markers.contains("posted-$year"))
            assertTrue(notices().isEmpty())
            return
        }
        ui.waitUntil(5000) { notices().size==1 }
        val notice=notices().single().notification
        assertEquals(WrappedNotice.CHANNEL,notice.channelId)
        assertNotEquals(DailyReminder.CHANNEL_ID,notice.channelId)
        assertEquals(R.drawable.ic_notification_wrapped, notice.smallIcon.resId)
        assertTrue(notice.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString().contains("Wrapped $year"))
        assertTrue(notice.extras.containsKey(android.app.Notification.EXTRA_PICTURE))
        assertTrue(markers.getBoolean("posted-$year",false))
        if (InstrumentationRegistry.getArguments().getString("showShade")=="yes") {
            val automation=instrumentation.uiAutomation
            automation.executeShellCommand("cmd statusbar expand-notifications").close()
            Thread.sleep(3500)
            // Optional manual inspection of System UI on the isolated emulator.
            if (InstrumentationRegistry.getArguments().getString("inspectShade") == "yes") {
                val marker = File(context.getExternalFilesDir(null), "wrapped-shade-ready")
                marker.writeText("ready")
                try {
                    ui.waitUntil(180_000) { marker.readText() == "done" }
                } finally { marker.delete() }
            }
            assertEquals(1,notices().size)
            val bitmap=automation.takeScreenshot()
            val file=File(context.getExternalFilesDir(null),"wrapped-v5/notification.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
            automation.executeShellCommand("cmd statusbar collapse").close()
            Thread.sleep(500)
        }
        manager.cancel(WrappedNotice.ID)
        ui.waitUntil(5000) {notices().isEmpty()}
        WrappedNotice.check(context,now)
        assertTrue(notices().isEmpty())
        WrappedNotice.check(context,now.plusYears(1))
        ui.waitUntil(5000) { notices().size==1 }
        assertTrue(markers.getBoolean("posted-${year+1}",false))
    }
}
