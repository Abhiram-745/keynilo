package app.safetykeyboard.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.R
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.PopIn
import app.safetykeyboard.ui.theme.SafetyMotion
import kotlinx.coroutines.delay

/**
 * The illustrations. Each scene is a stack of vector layers with the same canvas, so they line up exactly and every
 * layer can move on its own. Sources and the script that builds them are in tools/illustrations.
 */

/** Draws a scene at its design size, or smaller if there is less room. The layers scale together. */
@Composable
fun Scene(width: Dp, height: Dp, modifier: Modifier = Modifier, align: Alignment = Alignment.Center, content: @Composable BoxScope.(scale: Float) -> Unit) {
    BoxWithConstraints(modifier, contentAlignment = align) {
        val fit = minOf(maxWidth / width, maxHeight / height, 1.35f).coerceAtMost(if (maxWidth > 600.dp) 1.35f else 1f)
        // Below a third of its size a picture is only clutter: the words need the room more.
        if (fit > .33f) Box(Modifier.size(width * fit, height * fit)) { content(fit) }
    }
}

@Composable
private fun Layer(@DrawableRes id: Int, modifier: Modifier = Modifier) =
    Image(painterResource(id), contentDescription = null, modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)

/** One layer that pops in around [x], [y] (fractions of the canvas), such as a figure's feet or the middle of a shield. */
@Composable
private fun Pop(@DrawableRes id: Int, at: Int, x: Float, y: Float, inner: Modifier = Modifier, from: GraphicsLayerScope.(Float) -> Unit) =
    PopIn(at, Modifier.fillMaxSize(), from = {
        transformOrigin = TransformOrigin(x, y)
        from(it)
    }) { Layer(id, inner) }

/** 01. Teen and grandmother swing in from each side, then the bubble, the shield and the sparks. */
@Composable
fun WelcomeScene(modifier: Modifier = Modifier) = Scene(370.dp, 268.5.dp, modifier) { fit ->
    val still = LocalReducedMotion.current
    val drift = if (still) 0f else {
        val t by rememberInfiniteTransition(label = "bubble").animateFloat(
            0f, 1f, infiniteRepeatable(tween(2300, 900, CubicBezierEasing(.45f, 0f, .55f, 1f)), RepeatMode.Reverse), label = "drift",
        )
        t
    }
    val px = with(LocalDensity.current) { 1.dp.toPx() } * fit
    Pop(R.drawable.ill_welcome_bubble, 420, .466f, .207f, Modifier.graphicsLayer { translationY = -6 * px * drift }) {
        scaleX = 1 - .5f * it
        scaleY = scaleX
        translationY = 14 * px * it
    }
    Pop(R.drawable.ill_welcome_teen, 60, .25f, 1f) {
        translationX = -52 * px * it
        rotationZ = -7f * it
    }
    Pop(R.drawable.ill_welcome_gran, 150, .75f, 1f) {
        translationX = 52 * px * it
        rotationZ = 7f * it
    }
    Pop(R.drawable.ill_welcome_shield, 560, .466f, .447f) {
        scaleX = 1 - .6f * it
        scaleY = scaleX
    }
    Pop(R.drawable.ill_welcome_sparks, 760, .466f, .364f) {
        scaleX = 1 - .7f * it
        scaleY = scaleX
    }
}

/** 02a to 02c. The pager moves these as one piece. */
@Composable
fun ReadScene(modifier: Modifier = Modifier) =
    Scene(R.drawable.ill_read, modifier) { Layer(R.drawable.ill_read) }

@Composable
fun NudgeScene(modifier: Modifier = Modifier) = Scene(R.drawable.ill_nudge_teen, modifier) {
    Layer(R.drawable.ill_nudge_teen)
    Layer(R.drawable.ill_nudge_mascot)
}

@Composable
fun ChooseScene(modifier: Modifier = Modifier) = Scene(R.drawable.ill_choose_gran, modifier) {
    Layer(R.drawable.ill_choose_gran)
    Layer(R.drawable.ill_choose_tiles)
    Layer(R.drawable.ill_choose_hand)
}

/** A scene that takes its size from its first layer. */
@Composable
private fun Scene(@DrawableRes sizeOf: Int, modifier: Modifier, align: Alignment = Alignment.BottomCenter, content: @Composable BoxScope.(Float) -> Unit) {
    val size = painterResource(sizeOf).intrinsicSize
    with(LocalDensity.current) { Scene(size.width.toDp(), size.height.toDp(), modifier, align, content) }
}

/** 03. The house pops up, then the lock drops onto the phone. */
@Composable
fun PrivacyScene(modifier: Modifier = Modifier) = Scene(R.drawable.ill_privacy_house, modifier, Alignment.Center) {
    val grow: GraphicsLayerScope.(Float) -> Unit = { t ->
        scaleX = 1 - .18f * t
        scaleY = scaleX
        translationY = size.height * .06f * t
    }
    Pop(R.drawable.ill_privacy_house, 40, .5f, .968f, from = grow)
    Pop(R.drawable.ill_privacy_phone, 40, .5f, .921f, from = grow)
    Pop(R.drawable.ill_privacy_lock, 420, .635f, .806f) {
        translationY = -size.height * .22f * it
        rotationZ = -12f * it
    }
}

/** 04. A finger pushes the knob across, grey turns to green, and there are sparks. */
@Composable
fun TurnOnScene(modifier: Modifier = Modifier) = Scene(R.drawable.ill_turnon_keyboard, modifier, Alignment.Center) { fit ->
    val still = LocalReducedMotion.current
    val push = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (push.value < 1f) {
            delay(560)
            push.animateTo(1f, SafetyMotion.pop())
        }
    }
    val px = with(LocalDensity.current) { 1.dp.toPx() } * fit
    val on = { push.value.coerceIn(0f, 1f) }
    Layer(R.drawable.ill_turnon_track_off)
    Layer(R.drawable.ill_turnon_track_on, Modifier.graphicsLayer { alpha = on() })
    Layer(R.drawable.ill_turnon_knob, Modifier.graphicsLayer { translationX = KNOB_TRAVEL * px * (push.value - 1f) })
    Layer(R.drawable.ill_turnon_keyboard)
    Layer(R.drawable.ill_turnon_hand, Modifier.graphicsLayer { translationX = 40 * px * (push.value - 1f) })
    Pop(R.drawable.ill_turnon_sparks, 820, .796f, .323f) {
        scaleX = 1 - .7f * it
        scaleY = scaleX
    }
}

private const val KNOB_TRAVEL = 66.4f

/** 04b. Hands meet, sparks fly, then the shield drops in. */
@Composable
fun AllSetScene(modifier: Modifier = Modifier) = Scene(R.drawable.ill_allset_teen, modifier, Alignment.Center) { fit ->
    val px = with(LocalDensity.current) { 1.dp.toPx() } * fit
    Pop(R.drawable.ill_allset_grandad, 40, .85f, 1f) {
        translationX = 34 * px * it
        rotationZ = 6f * it
    }
    Pop(R.drawable.ill_allset_teen, 40, .15f, 1f) {
        translationX = -34 * px * it
        rotationZ = -6f * it
    }
    Pop(R.drawable.ill_allset_sparks, 330, .488f, .381f) {
        scaleX = 1 - .7f * it
        scaleY = scaleX
    }
    Pop(R.drawable.ill_allset_shield, 420, .488f, .132f) {
        translationY = -size.height * .14f * it
        scaleX = 1 - .6f * it
        scaleY = scaleX
    }
}

/** 08 and 09. These pages open often, so the pictures are simply there. */
@Composable
fun PeopleScene(modifier: Modifier = Modifier) = Scene(R.drawable.ill_people, modifier) { Layer(R.drawable.ill_people) }

@Composable
fun HelpScene(modifier: Modifier = Modifier) = Scene(R.drawable.ill_help, modifier) {
    Layer(R.drawable.ill_help)
    Pop(R.drawable.ill_help_heart, 260, .488f, .296f) {
        scaleX = 1 - .5f * it
        scaleY = scaleX
    }
}
