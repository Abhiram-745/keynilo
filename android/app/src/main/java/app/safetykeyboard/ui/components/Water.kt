package app.safetykeyboard.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * What makes the drop behave like water while it is held or on its way. It only changes the drop's shape, never where it
 * is: that stays with the springs that follow the finger.
 *
 *  * A loose spring stretches it along the way it moves. It swings past when the drop stops, so the drop squashes and
 *    settles instead of just halting.
 *  * Ripples run round its edge, strong after a quick move and faint while it is only held.
 *  * The end it moves towards is a little fuller than the end it drags behind.
 */
internal class Water {
    /** Above 0 it is long and thin, below 0 short and tall. */
    var stretch = 0f
        private set
    private var swing = 0f

    /** 0 is still water, 1 is well stirred. */
    var stir = 0f
        private set

    /** Which way it is going, -1 to 1, a moment behind the finger. */
    var drift = 0f
        private set

    /** How much it is being held, 0 to 1. */
    private var grip = 0f
    private var time = 0f

    /** It lies flat again, and there is nothing left to draw. */
    val calm: Boolean
        get() = abs(stretch) < .002f && abs(swing) < .02f && stir < .01f && grip < .01f && abs(drift) < .01f

    /** A finger takes it or lets it go: it gives a wobble. */
    fun splash() {
        swing += 1.4f
        stir = max(stir, .7f)
    }

    /** [seconds] on. [speed] is in tabs a second, positive towards the right of the screen. */
    fun step(seconds: Float, speed: Float, held: Boolean) {
        var left = seconds.coerceIn(0f, .05f)
        while (left > 0f) {
            val dt = min(left, .004f)   // small steps keep a stiff spring steady when a frame is late
            left -= dt
            time += dt
            val target = min(abs(speed) * .045f, .32f)
            swing += ((target - stretch) * STIFF - swing * DAMP) * dt
            stretch = (stretch + swing * dt).coerceIn(-.2f, .42f)
            val stirred = min(abs(speed) * .28f, 1f)
            stir += (stirred - stir) * ease(if (stirred > stir) .06f else .45f, dt)
            drift += ((speed * .3f).coerceIn(-1f, 1f) - drift) * ease(.09f, dt)
            grip += ((if (held) 1f else 0f) - grip) * ease(.12f, dt)
        }
    }

    fun still() {
        stretch = 0f; swing = 0f; stir = 0f; drift = 0f; grip = 0f
    }

    /** It never lies quite the same while held: this breathes in and out, a few hundredths of its size. */
    val breath: Float get() = grip * (.028f * sin(time * 6.3f) + .016f * sin(time * 10.7f + 1.3f))

    /**
     * Writes the edge of the drop into [path]: a pill that fills [area], with ripples of up to [wave] pixels and one end
     * fuller than the other. Still water is exactly the pill.
     */
    fun outline(path: Path, area: Rect, wave: Float) {
        val radius = min(area.height, area.width) / 2
        val straight = area.width - 2 * radius
        val round = (PI * radius).toFloat()
        val all = 2 * straight + 2 * round
        val swell = wave * (.3f * grip + .7f * stir)
        val taper = drift * .09f
        val middle = area.center
        path.reset()
        for (i in 0 until POINTS) {
            var along = all * i / POINTS
            val x: Float
            val y: Float
            val outX: Float
            val outY: Float
            if (along < straight) {   // the top, left to right
                x = area.left + radius + along; y = area.top; outX = 0f; outY = -1f
            } else if (along < straight + round) {   // the right end
                val a = (along - straight) / radius - (PI / 2).toFloat()
                outX = kotlin.math.cos(a); outY = sin(a)
                x = area.right - radius + radius * outX; y = middle.y + radius * outY
            } else if (along < 2 * straight + round) {   // the bottom, right to left
                along -= straight + round
                x = area.right - radius - along; y = area.bottom; outX = 0f; outY = 1f
            } else {   // the left end
                val a = (along - 2 * straight - round) / radius + (PI / 2).toFloat()
                outX = kotlin.math.cos(a); outY = sin(a)
                x = area.left + radius + radius * outX; y = middle.y + radius * outY
            }
            // Whole numbers of waves round the edge, so that it closes without a step.
            val turn = (2 * PI).toFloat() * i / POINTS
            val ripple = swell * (.6f * sin(3 * turn + time * 7.5f) + .4f * sin(5 * turn - time * 11f + 2f))
            val fuller = 1 + taper * ((x - middle.x) / (area.width / 2))
            val px = x + outX * ripple
            val py = middle.y + (y - middle.y) * fuller + outY * ripple
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun ease(within: Float, dt: Float) = 1 - exp(-dt / within)

    private companion object {
        const val STIFF = 260f
        const val DAMP = 9f   // well under the 32 that would stop it without a swing
        const val POINTS = 96
    }
}
