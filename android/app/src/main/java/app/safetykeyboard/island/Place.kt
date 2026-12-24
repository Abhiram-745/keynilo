package app.safetykeyboard.island

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import kotlin.math.hypot

/** The hole for the camera: its middle, from the top left of the screen, and its size. Two cameras side by side are one wide hole. */
data class Hole(val x: Dp, val y: Dp, val width: Dp, val height: Dp)

/** How the island goes with the camera of this phone. */
enum class Fit {
    /** A hole in the middle. The island is a pill with the camera exactly at its centre, as on an iPhone. */
    Around,

    /** A hole on the left or the right. A pill there would cover the clock, so the island hangs down from the camera. */
    Corner,

    /** A notch that is part of the edge. The island is a wider notch, with its content on both sides. */
    Notch,

    /** A notch too wide for that. The island is a deeper one. */
    WideNotch,

    /** No camera in the screen, or the phone lies on its side. */
    Free,
}

/** Everything about the top of the screen that the island needs. [bar] is how high the strip with the clock is. */
data class Place(val width: Dp, val bar: Dp, val hole: Hole? = null, val notch: Boolean = false) {
    val fit: Fit = when {
        hole == null -> Fit.Free
        notch -> if (hole.width + WING * 2 <= width * .56f) Fit.Notch else Fit.WideNotch
        hole.x in width * .38f..width * .62f -> Fit.Around
        else -> Fit.Corner
    }

    /** The camera is on the left, for [Fit.Corner]. */
    val left: Boolean get() = hole != null && hole.x < width / 2

    /** Can it lie around the camera when there is nothing to say? A notch is black enough by itself. */
    val canRest: Boolean get() = fit == Fit.Around || fit == Fit.Corner

    /** A window hangs from this line, and grows to both sides of it. */
    val axis: Dp get() = if (fit == Fit.Around || fit == Fit.Notch || fit == Fit.WideNotch) hole!!.x else width / 2

    /** How big the pictures in the small island are. */
    internal val glyph: Dp get() = if (fit == Fit.Around) (pill - 11.dp).coerceIn(17.dp, 24.dp) else 22.dp

    /** The same air above and below the camera, and never off the screen. */
    private val pill: Dp get() = when (fit) {
        Fit.Around -> max(hole!!.height + 10.dp, 30.dp).coerceAtMost((hole.y - 2.dp) * 2).coerceAtLeast(hole.height + 4.dp)
        else -> 34.dp
    }

    private val restWidth: Dp get() = max(hole!!.width + pill * 1.5f, pill * 2.4f)
    private val openWidth: Dp get() = (width - 16.dp).coerceAtMost(400.dp)

    /** Where the words of the open island start, from the top of the screen: just under the camera and the clock. */
    internal val wordsFrom: Dp get() = when (fit) {
        Fit.Free -> max(bar, 20.dp)
        else -> max(hole!!.y + max(hole.height / 2, 9.dp) + 8.dp, bar - 6.dp)
    }

    /** Is the drop a separate one? Where the island hangs down anyway, it can be tapped as it is. */
    internal val hasDrop: Boolean get() = fit == Fit.Around || fit == Fit.Notch || fit == Fit.Free
    internal val dropTop: Dp get() = max(bar, form(Face.Hidden, true, 0.dp).bottom) + 8.dp

    /** [rests] when it stays around the camera with nothing to say, and [words] is how high the open island has to be. */
    internal fun form(face: Face, rests: Boolean, words: Dp): Form = when (fit) {
        Fit.Around -> around(face, rests, words)
        Fit.Corner -> corner(face, rests, words)
        Fit.Notch, Fit.WideNotch -> notch(face, words)
        Fit.Free -> free(face, words)
    }

    private fun around(face: Face, rests: Boolean, words: Dp): Form {
        val hole = hole!!
        val top = hole.y - pill / 2
        fun pill(width: Dp) = Form(hole.x, top, width, pill, pill / 2)
        return when (face) {
            Face.Hidden, is Face.Waiting -> if (rests) pill(restWidth) else Form(hole.x, hole.y - hole.height / 2, hole.width, hole.height, hole.height / 2)
            is Face.Checking, is Face.Fine -> pill(restWidth + (glyph + 3.dp) * 2)
            is Face.Noticed -> pill(restWidth + (glyph + 8.dp) * 2)
            is Face.Speaking -> open(top, words)
        }
    }

    private fun corner(face: Face, rests: Boolean, words: Dp): Form {
        val hole = hole!!
        val top = (hole.y - hole.height / 2 - 5.dp).coerceAtLeast(0.dp)
        // Some cameras touch the side of the screen, and then the island does as well.
        val beside = if (left) hole.x - hole.width / 2 else this.width - hole.x - hole.width / 2
        val air = beside.coerceIn(0.dp, 2.dp)
        fun hung(width: Dp, height: Dp) = Form(hole.x.coerceIn(width / 2 + air, this.width - width / 2 - air), top, width, height, min(width, height) / 2)
            .let { if (beside < 4.dp) it.copy(corner = it.cornerAround(hole)) else it }
        return when (face) {
            Face.Hidden -> if (rests) hung(hole.width + 10.dp, hole.y + hole.height / 2 + 5.dp - top) else Form(hole.x, hole.y - hole.height / 2, hole.width, hole.height, hole.height / 2)
            is Face.Speaking -> open(min(top, 8.dp), words).let { it.copy(corner = it.cornerAround(hole)) }
            else -> max(hole.width + 10.dp, 44.dp).let { hung(it, bar + 44.dp - top) }.let { it.copy(corner = min(it.corner, 24.dp)) }
        }
    }

    private fun notch(face: Face, words: Dp): Form {
        val hole = hole!!
        val deep = hole.y + hole.height / 2
        return when (face) {
            Face.Hidden -> Form(hole.x, 0.dp, hole.width - 4.dp, deep - 4.dp, 16.dp)
            is Face.Speaking -> open(0.dp, words)
            else -> when {
                fit == Fit.WideNotch -> Form(hole.x, 0.dp, hole.width + 16.dp, max(deep, bar) + 44.dp, 26.dp)
                face is Face.Waiting -> notch(Face.Hidden, words)
                else -> Form(hole.x, 0.dp, hole.width + WING * 2, max(deep + 4.dp, 34.dp), 18.dp)
            }
        }
    }

    private fun free(face: Face, words: Dp): Form {
        val y = max(bar / 2, 21.dp)
        return when (face) {
            Face.Hidden, is Face.Waiting -> Form(width / 2, y, 0.dp, 0.dp, 0.dp)
            is Face.Speaking -> open(y - pill / 2, words)
            else -> Form(width / 2, y - pill / 2, if (face is Face.Noticed) 128.dp else 118.dp, pill, pill / 2)
        }
    }

    private fun open(top: Dp, words: Dp) = Form(width / 2, top, openWidth, words, 42.dp)

    /** The roundest corner, up to the usual one, that still leaves a rim of black around the camera. */
    private fun Form.cornerAround(hole: Hole): Dp {
        val x = if (left) hole.x - (this.x - width / 2) else this.x + width / 2 - hole.x
        val y = hole.y - top
        val reach = max(hole.width, hole.height).value / 2 + 4
        var corner = this.corner
        while (corner > 12.dp && x < corner && y < corner && hypot((corner - x).value, (corner - y).value) + reach > corner.value) corner -= 1.dp
        return corner
    }

    /** The person's own correction, for phones that say no more than roughly where their camera is. */
    fun nudged(x: Int, y: Int, size: Int) = copy(
        hole = hole?.let { Hole(it.x + x.dp, it.y + y.dp, (it.width + size.dp).coerceAtLeast(4.dp), (it.height + size.dp).coerceAtLeast(4.dp)) },
    )

    private companion object {
        val WING = 36.dp
    }
}

/** A shape on the screen: the middle and the top of it, its size, and its corners. */
internal data class Form(val x: Dp, val top: Dp, val width: Dp, val height: Dp, val corner: Dp) {
    val bottom: Dp get() = top + height
}

/**
 * From what Android says about the cutout to a [Place]. [left] to [bottom] is the box around it.
 * Some phones give a box that starts at the edge for a hole that does not. A narrow one is taken for a round hole at its lower end,
 * and one that touches the edge even then is part of it, like a teardrop.
 */
internal fun placeOf(width: Dp, bar: Dp, left: Dp, top: Dp, right: Dp, bottom: Dp): Place {
    val wide = right - left
    val high = bottom - top
    if (wide <= 0.dp || high <= 0.dp || wide > width * .7f) return Place(width, bar)
    val x = left + wide / 2
    val inCorner = left <= 1.dp || right >= width - 1.dp || x !in width * .3f..width * .7f
    val onEdge = top <= 1.dp
    val round = min(wide, high)
    return when {
        !inCorner && (onEdge && wide > 48.dp || bottom - round < 3.dp) -> Place(width, bar, Hole(x, bottom / 2, wide, bottom), notch = true)
        onEdge -> Place(width, bar, Hole(x, bottom - round / 2, wide, round))
        else -> Place(width, bar, Hole(x, top + high / 2, wide, high))
    }
}
