package com.malfreyt.alexandre.hamigo

import android.graphics.Canvas
import android.graphics.RectF
import androidx.core.graphics.withSave
import kotlin.math.*

/** Fraction of the entrance driven directly by the finger. The clock fills in the rest. */
internal fun storyEntrance(track: Track, distance: Float, clock: Float): Float {
    val scrub = when (track) {
        Track.COVER -> 0f
        Track.STYLE -> .16f
        else -> .43f
    }
    return clock + (1f - clock) * scrub * (1f - distance.coerceIn(0f,1f))
}

// All sizes use the same 360-unit grid as the posters.
internal data class StoryAnchor(val x: Float, val y: Float, val radius: Float, val mood: MascotMood,
                                val pose: MascotPose = MascotPose.WAVE, val tilt: Float = 0f)

/** Carry a single Pico above the moving backgrounds, in either direction, including a cancelled drag. */
internal fun Canvas.carryPico(from: StoryAnchor, to: StoryAnchor, t: Float, unit: Float, phase: Float,
                              medal: WrappedPoster?, toMystery: Boolean, viewportWidth: Float) = withSave {
    val travel = t*t*(3f-2f*t)
    val lift = sin(t*PI).toFloat()
    fun mix(a:Float,b:Float) = a + (b-a)*travel
    val x = viewportWidth*.5f + unit*(mix(from.x,to.x)-180f)
    val y = mix(from.y,to.y) - unit*lift*(if (medal != null) 14f else 61f)
    val radius = unit*(mix(from.radius,to.radius) + lift*(if (medal != null) 0f else 16f))
    translate(x,y)
    rotate(mix(from.tilt,to.tilt) + lift*(if(medal != null) 6f else -15f))
    if (medal != null) {
        WrappedArtwork.draw(this,RectF(-radius,-radius,radius,radius),Track.STYLE,phase)
        val wreathScale = radius/(151f-56.08f*travel)
        scale(wreathScale,wreathScale)
        medal.laurels(this,phase,travel)
    } else {
        val actor = if (t < .5f || toMystery) from else to
        if (toMystery) {
            val shrink = ((.78f - t)/.38f).coerceIn(0f,1f)
            if (shrink <= 0f) return@withSave
            scale(shrink,shrink)
        }
        PicoRenderer.draw(this,RectF(-radius,-radius,radius,radius),actor.mood,actor.pose,phase)
    }
}
