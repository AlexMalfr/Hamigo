package com.malfreyt.alexandre.hamigo

import android.graphics.*
import kotlin.math.*

/** A small record sleeve shared by the profile, the player and the system notification. */
internal object WrappedArtwork {
    const val dark = 0xff123c40.toInt()
    const val mint = 0xff70e4cc.toInt()
    const val yellow = 0xffffce66.toInt()
    const val pink = 0xffff8979.toInt()
    const val paper = 0xfffff8e8.toInt()
    fun background(track: Track) = when (track) {
        Track.COVER, Track.PEAK -> dark
        Track.ANSWERS -> mint
        Track.POWER -> yellow
        Track.RUN -> pink
        Track.STYLE, Track.FINALE -> paper
    }

    fun draw(c: Canvas, bounds: RectF, track: Track, phase: Float, showPico: Boolean = true) {
        c.save()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.translate(bounds.centerX(), bounds.centerY())
        val unit = min(bounds.width()/340f, bounds.height()/240f)
        c.scale(unit, unit)
        val accent = when (track) {
            Track.POWER, Track.COVER -> pink
            Track.PEAK, Track.RUN -> mint
            else -> yellow
        }
        val theta = phase * 2 * PI
        val wave = sin(theta).toFloat()
        fun star(x: Float, y: Float, size: Float, color: Int) {
            p.color = color
            c.save()
            c.translate(x, y)
            c.rotate(12 * wave)
            val path = Path()
            path.moveTo(0f, -size)
            repeat(4) {
                val angle = it * PI/2
                path.quadTo(0f, 0f, size*cos(angle).toFloat(), size*sin(angle).toFloat())
            }
            c.drawPath(path,p)
            c.restore()
        }
        c.save()
        c.rotate(-12f)
        p.strokeCap = Paint.Cap.ROUND
        when (track) {
            Track.ANSWERS, Track.PEAK -> {
                p.strokeWidth = 9f
                for (i in -13..13) {
                    val h = 22f + (1f + sin(i*1.3 + theta).toFloat())*17f + 8f*cos(i*.6f)
                    p.color = if (abs(i)%4==0) pink else if (track==Track.PEAK) mint else dark
                    c.drawLine(i*12f, -h, i*12f, h, p)
                }
                p.color = accent
                c.drawCircle(0f,0f,92f,p)
            }
            Track.RUN, Track.STYLE, Track.FINALE -> {
                c.rotate(phase * 40f)
                repeat(18) {
                    p.color = if (it%2==0) accent else if(track==Track.RUN) paper else pink
                    p.strokeWidth = 23f
                    c.drawLine(0f,0f,0f,103f,p)
                    c.rotate(20f)
                }
                p.color = if (track==Track.RUN) yellow else mint
                c.drawCircle(0f,0f,87f,p)
            }
            else -> {
                p.color = if(track==Track.COVER) mint else dark
                p.strokeWidth = 12f
                repeat(4) { i ->
                    val y = i*22f - 33f
                    c.drawLine(-156f + i*7, y, 156f - i*7, y, p)
                }
                p.color = 0xff09262b.toInt()
                c.drawCircle(0f,0f,111f,p)
                c.rotate(phase * 360f)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2.6f
                repeat(7) { i ->
                    val r = 109f-i*6
                    p.color = 0xff356065.toInt()
                    c.drawCircle(0f,0f,r,p)
                    p.color = if(i%2==0) mint else paper
                    c.drawArc(-r,-r,r,r,30f,33f,false,p)
                    c.drawArc(-r,-r,r,r,210f,33f,false,p)
                }
                p.style = Paint.Style.FILL
                p.color = accent
                c.drawCircle(0f,0f,74f,p)
            }
        }
        c.restore()
        val light = if (track==Track.COVER || track==Track.PEAK) yellow else dark
        if (track != Track.FINALE && track != Track.STYLE) {
            star(-123f,-65f,20f+3*wave,light)
            star(131f,64f,25f-4*wave,light)
        }
        if (track == Track.COVER || track == Track.POWER || track == Track.RUN) {
            star(147f,33f,9f,accent)
            star(-138f,80f,11f,accent)
        }
        val mood = when(track) {
            Track.COVER -> MascotMood.COOL
            Track.ANSWERS -> MascotMood.SHOCKED
            Track.RUN -> MascotMood.DETERMINED
            Track.POWER -> MascotMood.GOOFY
            Track.PEAK -> MascotMood.HAPPY
            Track.STYLE, Track.FINALE -> MascotMood.CELEBRATE
        }
        val pose = when(track) {
            Track.COVER, Track.RUN -> MascotPose.DANCE
            Track.STYLE, Track.FINALE, Track.POWER -> MascotPose.JUMP
            else -> MascotPose.WAVE
        }
        if (showPico) PicoRenderer.draw(c, RectF(-89f,-94f,89f,84f),mood,pose,phase)
        c.restore()
    }

    fun picture(year: Int, icon: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(if(icon) 300 else 960, if(icon) 300 else 420, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(dark)
        if (icon) draw(canvas,RectF(-60f,0f,360f,300f),Track.COVER,.2f)
        else {
            draw(canvas,RectF(405f,0f,956f,420f),Track.COVER,.2f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create("sans-serif-black",Typeface.BOLD)
                textSize = 62f
                color = mint
            }
            canvas.drawText("WRAPPED",48f,162f,p)
            p.textSize = 142f
            p.color = yellow
            canvas.drawText(year.toString(),40f,300f,p)
        }
        return bitmap
    }
}
