package app.safetykeyboard.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntRect
import app.safetykeyboard.R
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyMotion
import kotlinx.coroutines.delay

/**
 * The guardian: a little shield with a face, arms, trainers and a cape, the same one as on the landing page.
 * landing/art/3d/app.py renders its parts on one 660 x 730 grid and prints these numbers.
 */
internal enum class GuardianPart(@param:DrawableRes val image: Int, val box: IntRect) {
    Cape(R.drawable.art_guardian_cape, IntRect(121, 227, 559, 557)),
    /** The arm on the left and the legs. */
    Limbs(R.drawable.art_guardian_limbs, IntRect(86, 321, 436, 638)),
    /** The arm on the right, lifted to wave. */
    Arm(R.drawable.art_guardian_arm, IntRect(451, 231, 625, 390)),
    Body(R.drawable.art_guardian_body, IntRect(143, 171, 517, 553)),
    /** Closed eyes, to lay over the body's. */
    Blink(R.drawable.art_guardian_blink, IntRect(205, 270, 470, 392)),
    /** All of it, asleep. */
    Asleep(R.drawable.art_guardian_asleep, IntRect(94, 171, 571, 638)),
}

private val Whole = Rect(24f, 165f, 636f, 645f)
private val Portrait = Rect(141f, 169f, 519f, 555f)
private val Shoulder = Offset(493f, 359f)

enum class Mood { On, Resting }

/**
 * [mood] Resting is for when protection is not fully on: asleep, arms down, and no tick, because nothing is being checked.
 * [whole] false shows only the shield with its face, for small places. That one is always awake.
 * When [alive], it lifts its hand, waves once and blinks now and then. Reduced motion turns that off.
 */
@Composable
fun Mascot(modifier: Modifier = Modifier, mood: Mood = Mood.On, alive: Boolean = true, whole: Boolean = true) {
    val asleep = mood == Mood.Resting && whole
    val still = LocalReducedMotion.current || !alive || asleep
    val arm = remember(still) { Animatable(if (still) 0f else 100f) }
    var blinking by remember(still) { mutableStateOf(false) }
    if (!still) {
        LaunchedEffect(arm) {
            delay(420)
            arm.animateTo(0f, SafetyMotion.slide())
            repeat(2) {
                arm.animateTo(14f, tween(240))
                arm.animateTo(-10f, tween(280))
            }
            arm.animateTo(0f, tween(200))
            while (true) {
                delay(5200)
                blinking = true
                delay(140)
                blinking = false
            }
        }
    }
    val parts = when {
        asleep -> listOf(GuardianPart.Asleep)
        whole -> listOf(GuardianPart.Cape, GuardianPart.Limbs, GuardianPart.Arm, GuardianPart.Body, GuardianPart.Blink)
        else -> listOf(GuardianPart.Body, GuardianPart.Blink)
    }.map { it to key(it) { picture(it) } }
    val frame = if (whole) Whole else Portrait
    Canvas(modifier.aspectRatio(frame.width / frame.height)) {
        withTransform({
            scale(size.width / frame.width, size.height / frame.height, Offset.Zero)
            translate(-frame.left, -frame.top)
        }) {
            for ((part, image) in parts) when (part) {
                GuardianPart.Arm -> rotate(arm.value, Shoulder) { draw(image, part) }
                GuardianPart.Blink -> if (blinking) draw(image, part)
                else -> draw(image, part)
            }
        }
    }
}

/** Mostly shown far smaller than it is, and without mipmaps its edges would turn rough. */
@Composable
private fun picture(part: GuardianPart) = ImageBitmap.imageResource(part.image).also { it.asAndroidBitmap().setHasMipMap(true) }

private fun DrawScope.draw(image: ImageBitmap, part: GuardianPart) = drawImage(image, dstOffset = part.box.topLeft, dstSize = part.box.size)
