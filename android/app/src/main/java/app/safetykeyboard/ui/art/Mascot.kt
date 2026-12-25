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
    Cape(R.drawable.art_guardian_cape, IntRect(112, 227, 571, 572)),
    /** The arm on the left and the legs. */
    Limbs(R.drawable.art_guardian_limbs, IntRect(89, 344, 443, 638)),
    /** The arm on the right, lifted to wave. */
    Arm(R.drawable.art_guardian_arm, IntRect(460, 228, 632, 401)),
    Body(R.drawable.art_guardian_body, IntRect(134, 178, 528, 542)),
    /** Closed eyes, to lay over the body's. */
    Blink(R.drawable.art_guardian_blink, IntRect(195, 265, 480, 425)),
    Careful(R.drawable.art_guardian_careful, IntRect(185, 225, 490, 455)),
    Looking(R.drawable.art_guardian_looking, IntRect(185, 225, 490, 455)),
    /** All of it, asleep. */
    Asleep(R.drawable.art_guardian_asleep, IntRect(99, 178, 571, 638)),
}

private val Whole = Rect(30f, 172f, 650f, 645f)
private val Portrait = Rect(132f, 176f, 530f, 544f)
private val Shoulder = Offset(499f, 376f)

/** On is cheerful, Careful is attentive, for a warning, and Looking has its eyes on something to its side, for a check. */
enum class Mood { On, Careful, Looking, Resting }

/**
 * [mood] Resting is for when protection is not fully on: asleep, arms down, and no tick, because nothing is being checked.
 * [whole] false shows only the shield with its face, for small places. That one is always awake.
 * When [alive], it lifts its hand, waves once and, when cheerful, blinks now and then. Reduced motion turns that off.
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
    val face = when (mood) {
        Mood.Careful -> GuardianPart.Careful
        Mood.Looking -> GuardianPart.Looking
        else -> GuardianPart.Blink
    }
    val parts = when {
        asleep -> listOf(GuardianPart.Asleep)
        whole -> listOf(GuardianPart.Cape, GuardianPart.Limbs, GuardianPart.Arm, GuardianPart.Body, face)
        else -> listOf(GuardianPart.Body, face)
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
