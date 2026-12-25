package app.safetykeyboard.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.art.rememberSeconds
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** A tick, drawn as far as [part] says: 0 is nothing, and 1 is the whole tick of SafetyIcons.Check. */
internal fun DrawScope.tick(part: Float, colour: Color, wide: Float = 2.1f) {
    if (part <= 0f) return
    val a = Offset(4.9f, 12f)
    val b = Offset(9.7f, 16.8f)
    val c = Offset(19.1f, 7.2f)
    scale(size.width / 24f, size.height / 24f, Offset.Zero) {
        drawLine(colour, a, a + (b - a) * (part / .34f).coerceAtMost(1f), wide, StrokeCap.Round)
        if (part > .34f) drawLine(colour, b, b + (c - b) * ((part - .34f) / .66f), wide, StrokeCap.Round)
    }
}

/**
 * A round tick for something that is done or picked. When [on] becomes true, the circle fills from its middle, the tick is drawn
 * and a few strokes jump out. If it is [on] from the start, it is simply there, unless it should [arrive].
 */
@Composable
fun DrawnTick(on: Boolean, size: Dp, modifier: Modifier = Modifier, arrive: Boolean = false, fill: Color = SafetyColor.Accent, ink: Color = SafetyColor.OnAccent, empty: Color = Color.Transparent) {
    val still = LocalReducedMotion.current
    val circle = remember { Animatable(if (on && (still || !arrive)) 1f else 0f) }
    val stroke = remember { Animatable(circle.value) }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(on) {
        val to = if (on) 1f else 0f
        if (still) {
            circle.snapTo(to)
            stroke.snapTo(to)
        } else if (circle.value != to) {
            if (on) {
                launch { circle.animateTo(1f, SafetyMotion.pop()) }
                launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(620, 130, SafetyMotion.Emphasised))
                }
                stroke.animateTo(1f, tween(340, 130, SafetyMotion.Emphasised))
            } else {
                stroke.snapTo(0f)
                circle.animateTo(0f, tween(150))
            }
        }
    }
    val edge = SafetyColor.Edge
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        if (circle.value < 1f && empty != Color.Transparent) {
            drawCircle(empty, r)
            drawCircle(edge, r - .75f.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        }
        drawCircle(fill, r * circle.value.coerceAtLeast(0f))
        scale(.64f, .64f) { tick(stroke.value, ink) }
        val b = burst.value
        if (b > 0f && b < 1f) for (i in 0..7) rotate(i * 45f + 22.5f) {
            val from = r * (1.12f + .34f * b)
            val to = from + r * .34f * sin(b * PI.toFloat())
            drawLine(if (i % 2 == 0) SafetyColor.Green else SafetyColor.Yellow, center + Offset(from, 0f), center + Offset(to, 0f), r * .16f * (1 - b) + 1f, StrokeCap.Round)
        }
    }
}

/** Three dots that hop one after the other, next to words that say the same. */
@Composable
internal fun Hopping(colour: Color, modifier: Modifier = Modifier) {
    val seconds = rememberSeconds(!LocalReducedMotion.current)
    Canvas(modifier.size(30.dp, 20.dp)) {
        repeat(3) { i ->
            val x = (seconds.floatValue / .95f - i * .14f).mod(1f)
            val up = if (x < .5f) sin(x * 2 * PI.toFloat()) else 0f
            drawCircle(colour, 3.dp.toPx(), Offset((5 + 10 * i).dp.toPx(), size.height / 2 + (2 - 6 * up).dp.toPx()), alpha = .55f + .45f * up)
        }
    }
}

/** Counts up to [number] the first time that it is on the screen. */
@Composable
internal fun counted(number: Int): Int {
    val still = LocalReducedMotion.current
    var from by remember { mutableStateOf(if (still) number else 0) }
    val part = remember { Animatable(1f) }
    val target = remember { mutableStateOf(from) }
    LaunchedEffect(number) {
        from = target.value
        target.value = number
        if (still || from == number) return@LaunchedEffect
        part.snapTo(0f)
        part.animateTo(1f, tween(900, 150, SafetyMotion.Emphasised))
    }
    return if (still) number else (from + (target.value - from) * part.value).roundToInt()
}
