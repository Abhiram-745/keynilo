package app.safetykeyboard.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.safetykeyboard.R
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The guardian: a little shield with a leaf, arms and boots, the same one as on the landing page. It is drawn on the
 * page's 320 x 360 grid and mirrored about x = 160. landing/art/scenery.html paints the parts, and
 * `node art/render.mjs app` (from landing/) writes them here. The face is drawn on top, so that it can blink.
 */
internal enum class GuardianPart(@param:DrawableRes val image: Int, val box: Rect) {
    Body(R.drawable.art_guardian_body, Rect(Offset(48f, 71f), Size(224f, 234f))),
    Leaf(R.drawable.art_guardian_leaf, Rect(Offset(116f, 8f), Size(90f, 76f))),
    Legs(R.drawable.art_guardian_legs, Rect(Offset(97f, 256f), Size(126f, 76f))),
    /** The arm on the right, hanging down. Mirrored for the left. */
    Arm(R.drawable.art_guardian_arm, Rect(Offset(242f, 176f), Size(62f, 86f))),
}

private val Whole = Rect(12f, 6f, 308f, 334f)
private val Portrait = Rect(46f, 6f, 274f, 306f)
private val Shoulder = Offset(256f, 190f)
private const val WAVE = -102f
private val Coral = Color(0xFFFF7A59)

private val Smile by lazy { path("M144 189Q160 194 176 189Q174 211 160 211Q146 211 144 189Z") }
private val Tongue by lazy { path("M150 204Q160 196 170 204Q167 211 160 211Q153 211 150 204Z") }
private val Asleep by lazy { path("M106 167Q122 182 138 167M182 167Q198 182 214 167M149 194Q160 202 171 194") }
private val Tick by lazy { path("M146 247L156 257L176 236") }

private fun path(data: String) = PathParser().parsePathString(data).toPath()

enum class Mood { On, Resting }

/**
 * [mood] Resting is for when protection is not fully on: asleep, arms down, and no tick, because nothing is being checked.
 * [whole] false leaves out the arms and legs, for small places.
 * When [alive], it lifts its hand to wave, the tick draws itself in, and it blinks now and then. Reduced motion turns that off.
 */
@Composable
fun Mascot(modifier: Modifier = Modifier, mood: Mood = Mood.On, alive: Boolean = true, whole: Boolean = true) {
    val on = mood == Mood.On
    val still = LocalReducedMotion.current || !alive || !on
    val tick = remember(mood, still) { Animatable(if (still) 1f else 0f) }
    val lid = remember(mood, still) { Animatable(1f) }
    val arm = remember(mood, still) { Animatable(if (still && on) WAVE else 0f) }
    val leaf = remember(mood, still) { Animatable(if (on) 0f else 14f) }
    if (!still) {
        LaunchedEffect(tick) {
            delay(420)
            launch { tick.animateTo(1f, SafetyMotion.slide()) }
            arm.animateTo(WAVE, SafetyMotion.slide())
            while (true) {
                launch {
                    leaf.animateTo(-6f, tween(420))
                    leaf.animateTo(5f, tween(560))
                    leaf.animateTo(0f, tween(420))
                }
                repeat(2) {
                    arm.animateTo(WAVE + 16f, tween(240))
                    arm.animateTo(WAVE - 8f, tween(280))
                }
                arm.animateTo(WAVE, tween(200))
                delay(4200)
                lid.animateTo(.08f, tween(90))
                lid.animateTo(1f, tween(130))
            }
        }
    }
    val body = part(GuardianPart.Body)
    val sprout = part(GuardianPart.Leaf)
    val legs = if (whole) part(GuardianPart.Legs) else null
    val hand = if (whole) part(GuardianPart.Arm) else null
    val frame = if (whole) Whole else Portrait
    Canvas(modifier.aspectRatio(frame.width / frame.height)) {
        withTransform({
            scale(size.width / frame.width, size.height / frame.height, Offset.Zero)
            translate(-frame.left, -frame.top)
        }) {
            legs?.let { draw(it, GuardianPart.Legs) }
            hand?.let {
                scale(-1f, 1f, Offset(160f, 0f)) { draw(it, GuardianPart.Arm) }
                rotate(arm.value, Shoulder) { draw(it, GuardianPart.Arm) }
            }
            rotate(leaf.value, Offset(160f, 80f)) { draw(sprout, GuardianPart.Leaf) }
            draw(body, GuardianPart.Body)
            drawFace(on, lid.value)
            if (on) drawTick(tick.value.coerceIn(0f, 1f))
        }
    }
}

/** Mostly shown far smaller than it is, and without mipmaps the grain would turn into noise. */
@Composable
private fun part(part: GuardianPart) = ImageBitmap.imageResource(part.image).also { it.asAndroidBitmap().setHasMipMap(true) }

private fun DrawScope.draw(image: ImageBitmap, part: GuardianPart) = translate(part.box.left, part.box.top) {
    drawImage(image, dstOffset = IntOffset.Zero, dstSize = IntSize(part.box.width.toInt(), part.box.height.toInt()))
}

private fun DrawScope.drawFace(awake: Boolean, open: Float) {
    val ink = SafetyColor.Forest
    for (side in listOf(-1, 1)) drawOval(Coral.copy(alpha = .7f), Offset(160f + 65f * side - 14f, 192f), Size(28f, 18f))
    if (!awake) {
        drawPath(Asleep, ink, style = Stroke(6.5f, cap = StrokeCap.Round))
        return
    }
    for (x in listOf(122f, 198f)) scale(1f, open, Offset(x, 168f)) {
        drawOval(ink, Offset(x - 18f, 145f), Size(36f, 46f))
        drawCircle(Color.White, 7.5f, Offset(x - 6f, 158f))
        drawCircle(Color.White, 3.5f, Offset(x + 6f, 178f))
    }
    drawPath(Smile, ink)
    drawPath(Tongue, Coral)
}

private fun DrawScope.drawTick(progress: Float) {
    if (progress <= 0f) return
    val shown = if (progress >= 1f) Tick else Path().also { part ->
        PathMeasure().apply { setPath(Tick, false) }.let { it.getSegment(0f, it.length * progress, part, true) }
    }
    drawPath(shown, Color(0xFF3FA24B), style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
