package com.malfreyt.alexandre.hamigo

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
        val file=File(context.getExternalFilesDir(null),"wrapped/"+name+".png")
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

    private fun player(count:Int, name:String) {
        Assume.assumeTrue(LocalDate.now().monthValue==12)
        val zone=ZoneId.systemDefault()
        val year=LocalDate.now().year
        repeat(count) { n ->
            val time=LocalDate.of(year,3,1).plusDays((n/5).toLong()).atTime(12,0).atZone(zone)
            Progress(context,false,Clock.fixed(time.toInstant(),zone)).answer("test-$n",n%5!=4)
        }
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
        ui.onNodeWithTag("wrapped-banner").performClick()
        ui.waitUntil(10_000) {ui.onAllNodesWithTag("wrapped-player").fetchSemanticsNodes().isNotEmpty()}
        val size=when(count){0->4;1->5;else->6}
        repeat(size) { i ->
            ui.onNodeWithText("${i+1} / $size").assertExists()
            capture("$name-$i")
            if(i==0) {
                ui.mainClock.autoAdvance=false
                try {
                    ui.onNodeWithContentDescription("Lecture automatique").performClick()
                    ui.mainClock.advanceTimeBy(500)
                    ui.onNodeWithContentDescription("Pause").performClick()
                    ui.mainClock.advanceTimeBy(100)
                } finally { ui.mainClock.autoAdvance=true }
            }
            ui.onNodeWithTag("wrapped-next").performClick()
            ui.waitForIdle()
        }
        ui.onNodeWithText("1 / $size").assertExists()
        ui.onNodeWithText("Passer").performClick()
        ui.onNodeWithText("Rejouer").assertExists()
        ui.onNodeWithContentDescription("Précédent").performClick()
        ui.onNodeWithText("${size-1} / $size").assertExists()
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
                ui.onNodeWithText("1 / $size").assertExists()
                ui.onNodeWithTag("wrapped-player").performTouchInput { swipeLeft() }
                ui.onNodeWithText("2 / $size").assertExists()
                ui.onNodeWithContentDescription("Fermer").performClick()
                assertEquals("profile",model.route)
            }
        }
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
        assertTrue(markers.getBoolean("posted-$year",false))
        if (InstrumentationRegistry.getArguments().getString("showShade")=="yes") {
            val automation=instrumentation.uiAutomation
            automation.executeShellCommand("cmd statusbar expand-notifications").close()
            Thread.sleep(3500)
            assertEquals(1,notices().size)
            val bitmap=automation.takeScreenshot()
            val file=File(context.getExternalFilesDir(null),"wrapped/notification.png")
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
