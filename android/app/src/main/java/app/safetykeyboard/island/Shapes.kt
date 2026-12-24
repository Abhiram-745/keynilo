package app.safetykeyboard.island

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min

/**
 * One corner, from the side into the other side, as steps from the tip of the corner: x and y of each point, for a radius of 1.
 * [EASED] are the corners of an iPhone. An ordinary round one ([ROUND]) starts all at once, and the eye sees where.
 */
private val EASED = floatArrayOf(1.5287f, 0f, 1.0885f, 0f, .8684f, 0f, .6315f, .0749f, .3728f, .1691f, .1691f, .3728f, .0749f, .6315f, 0f, .8684f, 0f, 1.0885f, 0f, 1.5287f)
private val ROUND = floatArrayOf(1f, 0f, .874f, 0f, .7487f, .024f, .6315f, .0704f, .3748f, .1721f, .1721f, .3748f, .0704f, .6315f, .024f, .7487f, 0f, .874f, 0f, 1f)

/**
 * A box with corners that ease into the sides. Where there is no room for that they become round, so a pill has round ends.
 *
 * With a [shoulder] it hangs from the top edge of the screen: no corners there, but a curve that flows out of the edge.
 */
internal fun Path.smoothBox(box: Rect, corner: Float, shoulder: Float = 0f) {
    if (box.width <= 0 || box.height <= 0) return
    val half = min(box.width, box.height) / 2
    val r = min(corner, half)
    val ease = if (r > 0) ((half / r - 1) / (EASED[0] - 1)).coerceIn(0f, 1f) else 0f
    fun at(i: Int) = r * (ROUND[i] + (EASED[i] - ROUND[i]) * ease)

    /** The corner at [x], [y], with the box to the side of [inX] and [inY]. [turned] when it is entered along y. */
    fun Path.turn(x: Float, y: Float, inX: Int, inY: Int, turned: Boolean) {
        fun px(i: Int) = x + inX * at(if (turned) i * 2 + 1 else i * 2)
        fun py(i: Int) = y + inY * at(if (turned) i * 2 else i * 2 + 1)
        if (isEmpty) moveTo(px(0), py(0)) else lineTo(px(0), py(0))
        for (i in 1..7 step 3) cubicTo(px(i), py(i), px(i + 1), py(i + 1), px(i + 2), py(i + 2))
    }
    val (l, t, rt, b) = box
    val s = min(shoulder, box.height / 2)
    val shape = Path().apply {
        if (s > 0) {
            moveTo(l - s, t)
            lineTo(rt + s, t)
            cubicTo(rt + s * .4f, t, rt, t + s * .4f, rt, t + s)
        } else turn(rt, t, -1, 1, turned = false)
        turn(rt, b, -1, -1, turned = true)
        turn(l, b, 1, -1, turned = false)
        if (s > 0) {
            lineTo(l, t + s)
            cubicTo(l, t + s * .4f, l - s * .4f, t, l - s, t)
        } else turn(l, t, 1, 1, turned = true)
        close()
    }
    addPath(shape)
}

/** The thread of water between the island and a drop that is leaving it. It gets thinner as the drop falls, and then it snaps. */
internal fun Path.neck(x: Float, from: Float, drop: Offset, radius: Float, reach: Float) {
    val gap = drop.y - radius - from
    if (radius <= 0 || gap >= reach || gap < -radius * 1.6f) return
    val left = 1 - (gap / reach).coerceIn(0f, 1f)
    val waist = radius * .62f * left * left
    val top = radius * (.5f + .55f * left)
    val low = radius * .78f
    val end = drop.y - radius * .62f
    val middle = (from + end) / 2
    moveTo(x - top, from - 1)
    cubicTo(x - waist, from, x - waist, middle, x - waist, middle)
    cubicTo(x - waist, middle, x - waist, end - radius * .1f, x - low, end)
    lineTo(x + low, end)
    cubicTo(x + waist, end - radius * .1f, x + waist, middle, x + waist, middle)
    cubicTo(x + waist, middle, x + waist, from, x + top, from - 1)
    close()
}

/** What is written in the island ends where the island does. */
internal class SmoothShape(private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(Path().apply { smoothBox(Rect(Offset.Zero, size), with(density) { corner.toPx() }) })
}
