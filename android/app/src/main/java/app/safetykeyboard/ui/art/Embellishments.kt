package app.safetykeyboard.ui.art

import kotlin.math.exp
import kotlin.math.cos
import kotlin.math.sin
import app.safetykeyboard.ui.theme.LocalReducedMotion
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.rememberEntrance
import kotlin.math.atan2

private fun shape(data: String) = PathParser().parsePathString(data).toPath()

/** Brief travelling highlights, drawn separately from the object they frame. */
@Composable
fun StarBurst(modifier: Modifier, delay: Int, moonlit: Boolean = false) {
    val progress = rememberEntrance(delay)
    val star = remember { shape("M0 -10Q1 -1 8 0Q1 1 0 10Q-1 1 -8 0Q-1 -1 0 -10Z") }
    Canvas(modifier) {
        val t = progress.value
        val unit = size.minDimension / 120f
        fun spark(x: Float, y: Float, radius: Float, color: Color) {
            translate(size.width * (.5f + (x - .5f) * t), size.height * (.5f + (y - .5f) * t)) {
                scale(unit * radius * t, unit * radius * t, Offset.Zero) {
                    rotate((1 - t) * 95f, Offset.Zero) { drawPath(star, color) }
                }
            }
        }
        spark(.13f, .12f, .9f, SafetyColor.Yellow)
        if (!moonlit) spark(.90f, .09f, .68f, SafetyColor.White)
        spark(.95f, .67f, .78f, SafetyColor.Yellow)
        spark(.14f, .78f, .6f, SafetyColor.White)
    }
}

/** A paper plane lands beside the headline, hangs there for a moment and flies on. Then the next one comes. Its nose follows its own line. */
@Composable
internal fun LetterFlight(modifier: Modifier) {
    val still = LocalReducedMotion.current
    val seconds = rememberSeconds(!still)
    val route = remember {
        PathMeasure().apply {
            setPath(shape("M-20 125C23 20 73 28 136 48C223 76 222 9 184 17C147 25 172 109 286 32C330 2 380 -22 460 -60"), false)
        }
    }
    val stop = remember { PathMeasure().run { setPath(shape("M-20 125C23 20 73 28 136 48C223 76 222 9 184 17C147 25 172 109 286 32"), false); length } }
    val segment = remember { Path() }
    val pen = remember { Stroke(2.1f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f))) }
    val trail = if (LocalPalette.current.dark) Color(0xFF93CC88) else Color(0xFF5F9A61)
    val farWing = remember { shape("M-25 -18L30 0L-9 2Z") }
    val fold = remember { shape("M-9 2L30 0L-11 17Z") }
    val wing = remember { shape("M-4 7L30 0L2 23Z") }
    Canvas(modifier) {
        val t = seconds.floatValue % 9f
        val arrive = if (still) 1f else SOFT.transform(((t - .2f) / 1.2f).coerceIn(0f, 1f))
        val leave = if (still) 0f else AWAY.transform(((t - 6f) / 1.1f).coerceIn(0f, 1f))
        val tail = if (still) 0f else SOFT.transform(((t - 6.3f) / 1.3f).coerceIn(0f, 1f))
        if (arrive <= 0f || leave >= 1f && tail >= 1f) return@Canvas
        scale(size.width / 360f, size.height / 306f, Offset.Zero) {
            val distance = stop * arrive + (route.length - stop) * leave
            val hang = if (still) 0f else arrive * (1 - leave) * ((t - 1.4f) / 1.2f).coerceIn(0f, 1f)
            val tip = route.getPosition(distance) + Offset(1.5f * sin(t * 1.3f), 3f * sin(t * 2.1f)) * hang
            val tangent = route.getTangent(distance)
            segment.reset()
            route.getSegment(route.length * tail, (distance - 19f).coerceAtLeast(0f), segment, true)
            drawPath(segment, trail, style = pen)
            translate(tip.x, tip.y) {
                rotate(atan2(tangent.y, tangent.x) * 180f / Math.PI.toFloat() + 4f * hang * sin(t * 1.7f), Offset.Zero) {
                    drawPath(farWing, Color(0xFFFFD449))
                    drawPath(fold, Color(0xFFE89109))
                    drawPath(wing, Color(0xFFFFBC1B))
                }
            }
        }
    }
}

private val SOFT = CubicBezierEasing(.31f, .05f, .19f, 1f)
private val AWAY = CubicBezierEasing(.5f, 0f, .85f, .6f)

/** Snippets of paper that burst out once and flutter down, for the one moment that is worth a party. */
@Composable
internal fun Confetti(modifier: Modifier, delay: Int) {
    val fall = rememberEntrance(delay, tween(2600, easing = LinearEasing))
    val colours = listOf(SafetyColor.Green, SafetyColor.Yellow, Color(0xFFFF633D), Color(0xFF2F7D4F), Color(0xFFFFBC1B))
    Canvas(modifier) {
        val t = fall.value * 2.6f
        if (t <= 0f || fall.value >= 1f) return@Canvas
        val unit = size.width / 346f
        repeat(34) { i ->
            val random = java.util.Random(i * 7919L)
            val side = random.nextFloat() * 2 - 1
            val up = 230f + 210f * random.nextFloat()
            // Air slows a snippet of paper down quickly, and then it sinks at its own pace.
            val slowed = (1 - exp(-2.6f * t)) / 2.6f
            val x = 173f + side * 330f * slowed + 7f * sin(t * (3f + 3f * random.nextFloat()) + i)
            val y = 105f - up * slowed + 105f * t * t / (1f + .55f * t)
            translate(x * unit, y * unit) {
                rotate(i * 47f + t * (random.nextFloat() - .5f) * 520f, Offset.Zero) {
                    scale(1f, cos(t * (4f + 5f * random.nextFloat()) + i), Offset.Zero) {
                        val wide = (7f + 5f * random.nextFloat()) * unit
                        val high = (if (i % 3 == 0) wide / unit else 5f) * unit
                        drawRoundRect(colours[i % colours.size], Offset(-wide / 2, -high / 2), Size(wide, high), CornerRadius(if (i % 3 == 0) wide / 2 else 1.5f * unit), alpha = ((1 - fall.value) * 4f).coerceAtMost(1f))
                    }
                }
            }
        }
    }
}

/** Drawn in the same sky as the landscape. The horizon stays put as the light rises. */
@Composable
internal fun SkyLight(dark: Boolean, modifier: Modifier, alive: Boolean = true, press: () -> Float) {
    val seconds = rememberSeconds(alive && !LocalReducedMotion.current)
    val dawn = rememberEntrance(60, tween(640))
    val glint = remember { shape("M0 -6Q1 -1 5 0Q1 1 0 6Q-1 1 -5 0Q-1 -1 0 -6Z") }
    Canvas(modifier) {
        val t = dawn.value
        val unit = size.minDimension / 114f
        translate(size.width * .5f, size.height * (.45f + .25f * (1 - t) - .04f * press())) {
            scale(unit, unit, Offset.Zero) {
                if (dark) {
                    // The moon is part of the painting. A meteor crosses the aurora.
                    // It crosses when the page opens, and then now and again.
                    val again = seconds.floatValue % 7f - 6f
                    val f = if (again > 0f) again else t
                    val head = Offset(38f - 71f * f, -32f + 38f * f)
                    val glow = 4f * f * (1 - f)
                    drawLine(Color.White, head, head + Offset(24f, -13f) * glow, 1.2f, StrokeCap.Round, alpha = glow * .72f)
                    translate(head.x, head.y) { drawPath(glint, Color.White, glow) }
                } else {
                    val light = Color(0xFFFFBE31)
                    drawCircle(light, 36f, Offset.Zero, .16f * t)
                    drawCircle(Color(0xFFFFE27D), 24f, Offset.Zero, t)
                    drawCircle(light, 21f, Offset.Zero, t)
                    repeat(12) { i ->
                        rotate(i * 30f + 12f * (t - 1f) + 6f * press() + 5f * seconds.floatValue, Offset.Zero) {
                            drawLine(Color(0xFFFFF4BC), Offset(30f, 0f), Offset(30f + t * (if (i % 2 == 0) 9f else 5f), 0f),
                                strokeWidth = 3f, cap = StrokeCap.Round, alpha = t)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HighFiveHeart(modifier: Modifier) {
    val heart = remember { shape("M32 57C24 52 3 37 3 21C3 6 20 0 31 14C42 -1 60 4 61 19C62 33 46 49 32 57Z") }
    Canvas(modifier) {
        scale(size.width / 64f, size.height / 64f, Offset.Zero) {
            drawPath(heart, Color(0xFFFF633D))
            drawLine(Color(0xFFFFBE83), Offset(11f, 21f), Offset(14f, 16f), 4f, StrokeCap.Round)
        }
    }
}
