package com.malfreyt.alexandre.hamigo

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withSave
import com.malfreyt.alexandre.hamigo.WrappedArtwork.dark
import com.malfreyt.alexandre.hamigo.WrappedArtwork.mint
import com.malfreyt.alexandre.hamigo.WrappedArtwork.paper
import com.malfreyt.alexandre.hamigo.WrappedArtwork.pink
import com.malfreyt.alexandre.hamigo.WrappedArtwork.yellow
import kotlin.math.*

/** A single layout for the live illustration and its clean 9:16 still. Coordinates in a 360-unit column. */
internal class WrappedPoster(
    private val data: Wrapped, val story: Story, fontScale: Float = 1f
) {
    val background = WrappedArtwork.background(story.track)
    val ink = if (background == dark) paper else dark
    private val scale = fontScale.coerceAtLeast(1f)
    private val bold = Typeface.create("sans-serif-black",Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium",Typeface.NORMAL)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val recap = data.recap()
    private val cassette = story.track == Track.ANSWERS
    private val finale = story.track == Track.FINALE
    private val compactRecap = finale && scale >= 1.2f
    private val sideQuote = cassette && scale < 1.2f
    private val copy = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        typeface = medium
        textSize = (if (finale) 16f else 19f) * scale
    }
    private val caption = StaticLayout.Builder.obtain(story.caption,0,story.caption.length,copy,if(sideQuote) 221 else 316)
        .setAlignment(if(sideQuote) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
        .setIncludePad(false).setLineSpacing(1f,1.08f).build()
    private val streakDates = data.runEnd?.let {
        if (data.run == 1) it.wrappedDate() else "${it.minusDays(data.run - 1L).wrappedDate()} – ${it.wrappedDate()}"
    }
    private val correct = "${data.correct.wrappedNumber()} " + if (data.correct == 1) "bonne réponse" else "bonnes réponses"
    private val days = "${data.days} " + if (data.days == 1) "jour avec XP" else "jours avec XP"
    private val heroHeight = when (story.track) {
        Track.COVER -> 401f
        Track.ANSWERS -> if (sideQuote) 302f else 350f
        Track.POWER -> 339f
        Track.RUN -> 340f
        Track.PEAK -> 360f
        Track.STYLE -> 383f
        Track.FINALE -> if (compactRecap) 176f else 224f
    }
    private val row = 28f + 14f * (scale-1f).coerceAtMost(1f)
    val layoutHeight = heroHeight + max(caption.height.toFloat(), if(sideQuote) 112f else 0f) +
        if (finale) (if (story.note == null) 38f else 78f) + row*6 else 20f
    val description = buildList {
        add(story.label)
        if (finale) add("Ton style radio")
        add(story.headline)
        when(story.track) {
            Track.ANSWERS -> add(correct)
            Track.POWER -> add(days)
            Track.RUN -> streakDates?.let { add(it) }
            Track.PEAK -> add("${data.peakXp.wrappedNumber()} XP")
            Track.FINALE -> recap.forEach { (key,value) -> add("$key, $value") }
            else -> Unit
        }
        add(story.caption)
        story.note?.let { add(it) }
    }.joinToString(". ")

    private fun fill(tint:Int): Paint = p.apply { style=Paint.Style.FILL; color=tint }
    private fun stroke(tint:Int, weight:Float): Paint = p.apply {
        style=Paint.Style.STROKE; color=tint; strokeCap=Paint.Cap.ROUND; strokeWidth=weight
    }
    private fun Canvas.box(x:Float, y:Float, w:Float, h:Float, r:Float, tint:Int) =
        drawRoundRect(x,y,x+w,y+h,r,r,fill(tint))

    private fun Canvas.type(value:String, x:Float, y:Float, size:Float, width:Float, tint:Int=ink,
                            align:Paint.Align=Paint.Align.CENTER, heavy:Boolean=true) {
        fill(tint)
        if (value == story.label) p.alpha = (p.alpha*titleAlpha).roundToInt()
        p.typeface=if (heavy) bold else medium
        p.textSize=size
        p.textAlign=align
        val length=p.measureText(value)
        if(length>width) p.textSize *= width/length
        drawText(value,x,y-(p.ascent()+p.descent())/2,p)
    }
    private var titleAlpha = 1f
    private var carried = false
    val anchor = when (story.track) {
        Track.COVER -> StoryAnchor(180f,271.4f,90.85f,MascotMood.COOL,MascotPose.DANCE)
        Track.ANSWERS -> if (sideQuote) StoryAnchor(64f,356f,54f,MascotMood.SHOCKED)
            else StoryAnchor(278f,305f,45f,MascotMood.SHOCKED)
        Track.POWER -> StoryAnchor(282f,264f,52f,MascotMood.GOOFY,MascotPose.JUMP)
        Track.RUN -> StoryAnchor(276f,254f,77f,MascotMood.DETERMINED,MascotPose.DANCE)
        Track.PEAK -> StoryAnchor(277.22f,269.39f,40f,MascotMood.COOL,tilt=-4f)
        Track.STYLE -> StoryAnchor(180f,177f,151f,MascotMood.CELEBRATE)
        Track.FINALE -> StoryAnchor(180f,if(compactRecap) 70.54f else 96f,
            if(compactRecap) 58.85f else 94.92f,MascotMood.CELEBRATE)
    }

    private fun Canvas.pico(phase:Float, x:Float=anchor.x, y:Float=anchor.y) {
        if (carried) return
        val r = anchor.radius
        PicoRenderer.draw(this,RectF(x-r,y-r,x+r,y+r),anchor.mood,anchor.pose,phase)
    }

    // Each entrance is driven by the same 0..1 clock. Exports always use the settled frame.
    private fun Float.stage(start: Float, end: Float) = ((this - start) / (end - start)).coerceIn(0f,1f)
    private fun Float.ease() = 1f - (1f-this).pow(3)
    private fun Float.pop() = 1f + 2.4f*(this-1f).pow(3) + 1.4f*(this-1f).pow(2)

    private fun Canvas.counter(x:Float, y:Float, size:Float, width:Float, progress:Float) {
        val value = story.headline
        if (progress >= 1f || value == "0") {
            val zoom = .65f + .35f * progress.pop()
            withSave {
                scale(zoom,zoom,x,y)
                type(value,x,y,size,width)
            }
            return
        }
        fill(ink)
        p.typeface = bold
        p.textAlign = Paint.Align.CENTER
        p.textSize = size
        p.textSize *= min(1f, width / p.measureText(value))
        val step = p.textSize
        val baseline = y - (p.ascent()+p.descent())/2
        var left = x - p.measureText(value)/2
        withSave {
            clipRect(x-width/2-2,y-step/2,x+width/2+2,y+step/2)
            value.forEachIndexed { index, char ->
                val cell = p.measureText(value,index,index+1)
                if (char in '0'..'9') {
                    val delay = .25f * index / value.length
                    val steps = char.digitToInt().let { if (it < 3) it + 10 else it }
                    val travel = (1f - progress.stage(delay,.75f+delay).ease()) * steps
                    val remaining = floor(travel).toInt()
                    val digit = (steps+10-remaining) % 10
                    val base = baseline + (travel - remaining)*step
                    drawText(digit.toString(),left+cell/2,base,p)
                    drawText(((digit+9)%10).toString(),left+cell/2,base-step,p)
                }
                left += cell
            }
        }
    }

    fun draw(canvas:Canvas, phase:Float, reveal:Float=1f, carry:Boolean=false, zoom:Float=1f) = with(canvas) {
        titleAlpha = 1f - zoom.stage(1.05f,1.42f)
        carried = carry
        when (story.track) {
            Track.COVER -> {
                type(story.label,180f,32f,29f,316f)
                type(story.headline,180f,108f,100f,322f,yellow)
                withSave {
                    val zoom = .65f + .35f*reveal.stage(0f,.84f).pop()
                    scale(zoom,zoom,180f,276f)
                    rotate(-22f*(1f-reveal.ease()),180f,276f)
                    WrappedArtwork.draw(this,RectF(0f,154f,360f,399f),Track.COVER,phase,showPico = !carried)
                }
            }
            Track.ANSWERS -> answers(phase,reveal)
            Track.POWER -> power(phase,reveal)
            Track.RUN -> runCalendar(phase,reveal)
            Track.PEAK -> ticket(phase,reveal)
            Track.STYLE -> award(phase,reveal)
            Track.FINALE -> recapHeader(phase,reveal)
        }
        val entrance = reveal.stage(if (story.track == Track.STYLE) .76f else .24f, .95f).ease()
        if (entrance > 0) withSave {
            val dy = if (sideQuote) max(0f,(112-caption.height)/2f) else 0f
            translate(if (sideQuote) 120f else 22f, heroHeight + dy + 14f*(1f-entrance))
            copy.alpha = (255*entrance).roundToInt()
            caption.draw(this)
        }
        if (finale) {
            val top=heroHeight+caption.height+16f
            box(16f,top,328f,row*6+14f,19f,dark)
            recap.forEachIndexed { index, (key,value) ->
                val y=top+7f+(index+.5f)*row
                type(key,32f,y,15f*scale,127f,paper,Paint.Align.LEFT,false)
                val entry=reveal.stage(.07f*index,.6f+.07f*index).ease()
                withSave {
                    clipRect(164f,y-row/2,328f,y+row/2)
                    type(value,328f+170f*(1f-entry),y,17f*scale,162f,if(index%2==0) mint else yellow,Paint.Align.RIGHT)
                }
                if(index<5) drawLine(33f,y+row/2,327f,y+row/2,stroke(0x33ffffff,1f))
            }
            story.note?.let { type(it,180f,layoutHeight-21f,13f*scale,312f,dark,heavy=false) }
        }
    }


    private fun Canvas.answers(phase:Float, reveal:Float) {
        type(story.label,23f,28f,34f,290f,dark,Paint.Align.LEFT)
        withSave {
            rotate(-5f - 6f*(1f-reveal.stage(0f,.6f).pop()),180f,167f)
            box(22f,75f,316f,202f,20f,0x33123c40)
            box(22f,68f,316f,202f,20f,dark)
            box(34f,81f,292f,145f,12f,paper)
            box(45f,96f,33f,33f,7f,pink)
            type("A",61f,112f,22f,25f)
            counter(180f,116f,57f,187f,reveal.stage(.08f,.96f))
            for(i in 0..2) box(34f,151f+i*18,292f,18f,0f,listOf(yellow,pink,mint)[i])
            box(82f,147f,196f,62f,31f,dark)
            box(150f,169f,60f,18f,5f,paper)
            for (x in listOf(116f,244f)) withSave {
                rotate(phase*360+180f*reveal.ease(),x,178f)
                drawCircle(x,178f,21f,fill(paper))
                repeat(8) {
                    drawLine(x,162f,x,167f,stroke(dark,4f))
                    rotate(45f,x,178f)
                }
                drawCircle(x,178f,7f,fill(dark))
            }
            type(correct,180f,247f,19f*scale,260f,paper)
        }
        pico(phase)
    }

    private fun Canvas.power(phase:Float, reveal:Float) {
        type(story.label,180f,28f,29f,316f)
        // The arc is a decorative tuning dial, not a percent of an imaginary annual target.
        val sweep = reveal.stage(0f,.7f).ease()
        drawArc(29f,69f,331f,371f,180f,180f*sweep,false,stroke(dark,4f))
        withSave {
            repeat((37*sweep).roundToInt()) { i ->
                drawLine(43f,220f,if(i%3==0) 61f else 50f,220f,stroke(if(i>28) 0xffb93c32.toInt() else dark,if(i%3==0) 5f else 3f))
                rotate(5f,180f,220f)
            }
        }
        counter(180f,191f,79f,213f,reveal.stage(.05f,.95f))
        withSave {
            val zoom = reveal.stage(.24f,.89f).pop().coerceAtLeast(0f)
            scale(zoom,zoom,180f,268f)
            box(26f,231f,308f,74f,37f,dark)
            type(days,48f,268f,21f*scale,190f,paper,Paint.Align.LEFT)
            drawCircle(282f,265f,51f,fill(mint))
            pico(phase)
        }
    }

    private fun Canvas.runCalendar(phase:Float, reveal:Float) {
        type(story.label,180f,29f,26f,320f)
        withSave {
            rotate(4f,162f,174f)
            box(38f,98f,237f,195f,21f,dark)
        }
        withSave {
            rotate(-5f,148f,174f)
            scale(1f, .1f+.9f*reveal.stage(0f,.7f).pop(),148f,79f)
            box(26f,79f,242f,206f,20f,paper)
            box(26f,79f,242f,51f,18f,dark)
            box(26f,109f,242f,21f,0f,dark)
            repeat(5) { i -> box(51f+i*45,66f,11f,33f,6f,yellow) }
            type(story.headline,147f,170f,54f,210f)
            type(streakDates.orEmpty(),135f,214f,15f*scale,179f,dark,heavy=false)
            repeat((6*reveal.stage(.38f,.96f)).roundToInt()) { i -> box(48f+i*27,248f,19f,9f,5f,if(i%2==0) mint else yellow) }
        }
        pico(phase)
    }

    private fun Canvas.ticket(phase:Float, reveal:Float) {
        type(story.label,180f,26f,29f,316f)
        withSave {
            clipRect(0f,53f,360f,354f)
            val drop = reveal.stage(0f,.85f).pop()
            translate(0f,-85f*(1f-drop))
            rotate(7f-11f*drop,180f,198f)
            box(29f,78f,302f,242f,18f,mint)
            type(story.headline,180f,124f,40f,272f,dark)
            type("${data.peakXp.wrappedNumber()} XP",180f,181f,58f,270f,dark)
            repeat(23) { i -> drawLine(49f+i*12,231f,53f+i*12,231f,stroke(dark,2f)) }
            for (x in listOf(29f,331f)) drawCircle(x,231f,12f,fill(dark))
            repeat(24) { i ->
                val h = 8f+16f*abs(sin(i*.6f+phase*2f*PI.toFloat()))
                drawLine(50f+i*7,275f-h,50f+i*7,275f+h,stroke(dark,4f))
            }
            pico(phase,272f,276f)
        }
    }

    private fun Canvas.recapHeader(phase:Float, reveal:Float) {
        type(story.label,180f,14f,if (compactRecap) 23f else 20f,310f,dark)
        withSave {
            val zoom = (.82f + .18f*reveal.stage(0f,.65f).pop()) * if (compactRecap) .62f else 1f
            scale(zoom,zoom,180f,29f)
            if (!carried) {
                WrappedArtwork.draw(this,RectF(80f,29f,280f,163f),Track.FINALE,phase)
                translate(180f,96f)
                laurels(this,phase,1f)
            }
        }
        type("TON STYLE RADIO",180f,heroHeight-55f,13f*scale,314f,0xff086769.toInt())
        type(story.headline,180f,heroHeight-26f,36f,322f,dark)
    }

    private fun Canvas.award(phase:Float, reveal:Float) {
        val opacity = 1f - reveal.stage(.5f,.56f) + reveal.stage(.63f,.73f)
        type(story.label,180f,26f,32f,317f,(ink and 0xffffff) or ((255*opacity).roundToInt() shl 24))
        // The radio winds up for 1.2 s, contracts for a beat, then breaks into a shockwave.
        val heat = reveal.stage(.16f,.56f)
        val burst = reveal.stage(.56f,.90f)
        if (reveal < .56f) {
            val charge = heat * heat
            val wave = sin(heat * (9f + 32f*heat))
            val squash = reveal.stage(.508f,.56f)
            val wobble = wave * (.02f+.068f*charge)
            val zoom = .72f + .28f*reveal.stage(0f,.19f).pop() + .21f*charge - .41f*squash
            withSave {
                translate(4f*wave*charge,3.8f*charge*cos(heat*59f))
                rotate(6f*wave*charge,180f,177f)
                scale(zoom+wobble,zoom-wobble,180f,177f)
                // Bubbles swell at the rim, then collapse into the coin.
                for (i in 0 until 13) {
                    val angle = i*2.39996f
                    val pulse = (.5f+.5f*sin(heat*(17f+i)+i*5f)) * heat
                    val radius = 81f+20f*pulse
                    drawCircle(180f+radius*cos(angle),177f+radius*sin(angle),
                        (6f+10f*pulse)*heat,fill(if (i%2==0) pink else yellow))
                }
                drawCircle(180f,177f,87f,fill(dark))
                drawCircle(180f,177f,76f,stroke(mint,3f))
                drawArc(98f,95f,262f,259f,-90f,360f*heat,false,stroke(yellow,4f))
                type("?",180f,172f,96f,110f,yellow)
            }
        }
        if (burst > 0f && burst < .87f) {
            val blast = (burst/.87f).coerceIn(0f,1f)
            val radius = 94f+165f*blast.ease()
            drawCircle(180f,177f,radius,stroke(yellow,16f*(1f-blast)))
            repeat(22) { i ->
                val angle = i*2.39996f
                val r = radius*(.62f+.12f*(i%4))
                val x = 180f + r*cos(angle)
                val y = 177f + r*sin(angle)+44f*blast*blast
                withSave {
                    rotate(i*17f+blast*260f,x,y)
                    scale(1f-blast,1f-blast,x,y)
                    box(x,y,8f,19f,4f,when(i%3){0->pink;1->mint;else->dark})
                }
            }
        }
        if (reveal >= .56f && !carried) withSave {
            val zoom = 1f + 1.45f*(1f-burst.stage(0f,.86f).pop())
            scale(zoom,zoom,180f,177f)
            rotate(-24f*(1f-burst.ease()),180f,177f)
            WrappedArtwork.draw(this,RectF(29f,67f,331f,287f),Track.STYLE,phase)
        }
        if (burst > .14f && !carried) withSave {
            translate(180f,177f)
            laurels(this,phase,0f,burst)
        }
        val name = reveal.stage(.64f,.9f).pop()
        if (name > 0f) withSave {
            scale(name,name,180f,346f)
            type(story.headline,180f,346f,44f,310f,dark)
        }
    }


    /** Interpolate the whole wreath along with the medal, in coordinates relative to its centre. */
    fun laurels(canvas:Canvas, phase:Float, travel:Float, burst:Float = 1f) = with(canvas) {
        val spread = burst.stage(.14f,1f).pop()
        val rx = 142f-41f*travel
        val ry = 139f-43f*travel
        val cy = -5f-18f*travel
        val start = 7f+6f*travel
        for(side in listOf(-1,1)) withSave {
            scale(side.toFloat(),1f)
            rotate(18f*(1-spread))
            drawArc(-rx,cy-ry,rx,cy+ry,start,(53f-5f*travel)*spread,false,stroke(dark,3.2f-.8f*travel))
            repeat(7) { i ->
                val angle = start+i*8f
                val a = angle*PI/180
                withSave {
                    translate(rx*cos(a).toFloat(),cy+ry*sin(a).toFloat())
                    rotate(angle + 7f*(1f-travel))
                    val leaf = spread*(1f-.18f*travel)*(if (i==6) 1f-travel else 1f)
                    scale(leaf,leaf)
                    drawOval(1f,-10f,19f,1f,fill(dark))
                    drawOval(-15f,-10f,-1f,2f,fill(0xff087f82.toInt()))
                }
            }
            repeat(6) { i -> withSave {
                val x=(97f-9f*travel+(i%3)*26f)*spread
                val y=-(104f-52f*travel-i*(12f-2f*travel))*spread+(5f-travel)*sin(phase*2f*PI.toFloat()+i)
                translate(x,y)
                rotate(30f+i*60+100f*(1f-burst))
                val size=(1f-.17f*travel)*(if (i==5) 1f-travel else 1f)
                scale(size,size)
                box(0f,0f,7f,15f,3.5f,when(i%3){0->pink;1->mint;else->yellow})
            } }
        }
    }

    fun render(index:Int, count:Int): Bitmap {
        val bitmap=Bitmap.createBitmap(1080,1920,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap)
        c.drawColor(background)
        c.scale(3f,3f)
        c.type("HAMIGO WRAPPED  ${data.through.year}",180f,26f,12f,320f,ink)
        c.withSave {
            val fit=min(1f,562f/layoutHeight)
            translate(180f*(1-fit),326f-layoutHeight*fit/2)
            scale(fit,fit)
            draw(this,.17f)
        }
        for(i in 0 until count) {
            val length=320f/count
            c.box(20f+i*length,613f,length-4,4f,2f,if(i<=index) ink else (ink and 0xffffff) or 0x33000000)
        }
        return bitmap
    }
}
