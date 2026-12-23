package app.safetykeyboard.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.safetykeyboard.R
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import kotlinx.coroutines.delay

/**
 * The shield with the friendly face. Drawn on a 120 x 132 grid:
 *
 *  - The outline is mirrored exactly about x = 60, with the same corner on both shoulders.
 *  - Eyes, smile and tick share that axis. The eyes sit 18 either side of it, and the smile spans 23.
 *  - Smile and tick use one 6-unit stroke with round ends, and the eyes are 10 wide to match its weight.
 *  - The tick is 24 wide and runs from 48 to 72, so its box is centred on the axis as well.
 *  - The shield narrows towards the bottom, so its visual centre (y = 64.2, the middle of its area) is above the middle
 *    of its box. The face, from the top of the eyes (34) to the bottom of the tick (94.5), is centred on that point.
 *
 * MascotTest measures all of this, here and in the launcher and splash icons.
 */
object MascotShape {
    const val WIDTH = 120f
    const val HEIGHT = 132f
    const val SHIELD = "M60 5C62.8 5 65.3 6 67.4 7.9C76.4 16 88.3 21.2 101.4 22.6C108.3 23.3 113 28.2 113 35V54C113 87.5 94.6 112.6 66.6 125.4C62.4 127.3 57.6 127.3 53.4 125.4C25.4 112.6 7 87.5 7 54V35C7 28.2 11.7 23.3 18.6 22.6C31.7 21.2 43.6 16 52.6 7.9C54.7 6 57.2 5 60 5Z"
    const val SMILE = "M48.5 54C51 59.5 55 62.3 60 62.3C65 62.3 69 59.5 71.5 54"
    const val TICK = "M48 83.5L56 91.5L72 75.5"
    const val STROKE = 6f
    const val EYES = 40.5f

    val shield: Path by lazy { PathParser().parsePathString(SHIELD).toPath() }
    val smile: Path by lazy { PathParser().parsePathString(SMILE).toPath() }
    val tick: Path by lazy { PathParser().parsePathString(TICK).toPath() }
}

enum class Mood { On, Resting }

/**
 * [mood] Resting is for when protection is not fully on: eyes closed, and no tick, because nothing is being checked.
 * When [alive], the tick draws itself in and the eyes blink now and then. Reduced motion turns both off.
 */
@Composable
fun Mascot(modifier: Modifier = Modifier, mood: Mood = Mood.On, alive: Boolean = true) {
    val still = LocalReducedMotion.current || !alive || mood == Mood.Resting
    val tick = remember(mood, still) { Animatable(if (still) 1f else 0f) }
    val lid = remember(mood, still) { Animatable(1f) }
    if (!still) {
        LaunchedEffect(tick) {
            delay(420)
            tick.animateTo(1f, SafetyMotion.slide())
            while (true) {
                delay(5200)
                lid.animateTo(.12f, androidx.compose.animation.core.tween(90))
                lid.animateTo(1f, androidx.compose.animation.core.tween(130))
            }
        }
    }
    val dark = LocalPalette.current.dark
    val shell = when (mood) {
        Mood.On -> if (dark) R.drawable.art_shield_night else R.drawable.art_shield
        Mood.Resting -> if (dark) R.drawable.art_shield_lavender else R.drawable.art_shield_honey
    }
    val ink = if (dark) Color(0xFF0D2730) else SafetyColor.Forest
    // Only the face needs to redraw during a blink.
    Box(modifier.aspectRatio(MascotShape.WIDTH / MascotShape.HEIGHT)) {
        Image(painterResource(shell), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / MascotShape.WIDTH, size.height / MascotShape.HEIGHT, Offset.Zero) {
                translate(top = if (mood == Mood.On) 0f else 12.5f) {
                    drawFace(mood, ink, lid.value, tick.value.coerceIn(0f, 1f))
                }
            }
        }
    }
}

private fun DrawScope.drawFace(mood: Mood, ink: Color, open: Float, tick: Float) {
    val stroke = Stroke(MascotShape.STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round)
    repeat(2) { eye ->
        val x = 42f + 36f * eye
        if (mood == Mood.On) {
            val h = 13f * open
            drawOval(ink, Offset(x - 5f, MascotShape.EYES - h / 2), Size(10f, h.coerceAtLeast(3f)))
        } else {
            drawArc(ink, 20f, 140f, false, Offset(x - 6.5f, MascotShape.EYES - 7.5f), Size(13f, 11f), style = Stroke(4.5f, cap = StrokeCap.Round))
        }
    }
    drawPath(MascotShape.smile, ink, style = stroke)
    if (mood == Mood.On && tick >= 1f) {
        drawPath(MascotShape.tick, ink, style = stroke)
    } else if (mood == Mood.On && tick > 0f) {
        val measure = PathMeasure().apply { setPath(MascotShape.tick, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * tick, drawn, true)
        drawPath(drawn, ink, style = stroke)
    }
}
