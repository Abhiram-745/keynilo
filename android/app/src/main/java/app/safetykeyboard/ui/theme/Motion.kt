package app.safetykeyboard.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Springs and curves from the motion sheet. */
object SafetyMotion {
    fun <T> pop() = spring<T>(dampingRatio = 0.60f, stiffness = 260f)
    fun <T> slide() = spring<T>(dampingRatio = 0.86f, stiffness = 380f)
    fun <T> toggle() = spring<T>(dampingRatio = 0.72f, stiffness = 420f)
    fun <T> drop() = spring<T>(dampingRatio = 0.78f, stiffness = 340f)
    val Emphasised = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val press = tween<Float>(90, easing = Emphasised)
    val release = spring<Float>(dampingRatio = .62f, stiffness = 490f)
}

/** True when the person has turned animations off in Android settings. Everything then appears in its final place. */
val LocalReducedMotion = staticCompositionLocalOf { false }

fun Context.animationsOff(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * Runs 0 to 1 once, [delayMs] after it first appears, and overshoots a little on the way.
 * With reduced motion it starts at 1.
 */
@Composable
fun rememberEntrance(delayMs: Int, spring: androidx.compose.animation.core.AnimationSpec<Float> = SafetyMotion.pop()): Animatable<Float, *> {
    val still = LocalReducedMotion.current
    val t = remember(still) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(t) {
        if (t.value < 1f) {
            delay(delayMs.toLong())
            t.animateTo(1f, spring)
        }
    }
    return t
}

/** Pops one layer of an illustration in. [from] gets the distance still to go: 1 at the start, 0 when it has landed. */
@Composable
fun PopIn(delayMs: Int, modifier: Modifier = Modifier, from: GraphicsLayerScope.(Float) -> Unit, content: @Composable () -> Unit) {
    val t = rememberEntrance(delayMs)
    Box(
        modifier.graphicsLayer {
            alpha = (t.value * 2).coerceIn(0f, 1f)
            from(1f - t.value)
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 02a to 02c: the picture travels further than the words, with a subtle change in depth. [offset] is page minus scroll position. */
fun Modifier.pagerIllustration(offset: () -> Float) = graphicsLayer {
    val o = offset()
    val far = abs(o).coerceAtMost(1f)
    translationX = size.width * 0.18f * o
    scaleX = 1f - 0.04f * far
    scaleY = scaleX
    alpha = 1f - far
}

/** The old words are gone before the new ones land. */
fun Modifier.pagerText(offset: () -> Float) = graphicsLayer { alpha = (1f - 2.2f * abs(offset())).coerceIn(0f, 1f) }

object SafetyTransitions {
    // Between set-up steps: a quick fade. New pieces then arrive by themselves, and the buttons hold still.
    val setupIn = fadeIn(tween(215, easing = SafetyMotion.Emphasised))
    val setupOut = fadeOut(tween(125, easing = LinearEasing))

    // Between tabs: fade through, never both screens at once.
    fun tabIn(rise: Int) = fadeIn(tween(235, 75, SafetyMotion.Emphasised)) + slideInVertically(tween(275, 75, SafetyMotion.Emphasised)) { rise }
    val tabOut = fadeOut(tween(90, easing = LinearEasing))

    // Into a detail screen, over the tab bar, and back out again.
    private val slide = spring(0.86f, 380f, IntOffset.VisibilityThreshold)
    private val leave = tween<IntOffset>(340, easing = CubicBezierEasing(.3f, 0f, .2f, 1f))
    val detailIn = slideInHorizontally(slide) { it }
    val behindOut = slideOutHorizontally(slide) { -it * 24 / 100 }
    val behindIn = slideInHorizontally(leave) { -it * 24 / 100 }
    val detailOut = slideOutHorizontally(leave) { it }

    // The keyboard warning: space opens above the keys and the card rises into it. No shake, no sound.
    val warnIn: EnterTransition = expandVertically(spring(0.86f, 380f), Alignment.Top) + fadeIn(tween(220, 80)) +
        slideInVertically(slide) { it / 8 }
    val warnOut = shrinkVertically(tween(280, easing = SafetyMotion.Emphasised), Alignment.Top) + fadeOut(tween(120))
}
