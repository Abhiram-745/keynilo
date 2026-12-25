package app.safetykeyboard.ui.art

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import app.safetykeyboard.ui.theme.LocalReducedMotion
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.compose.LottieAnimation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * People who are drawn in parts and move at their joints. They are Lottie files, drawn and animated in landing/art/people/.
 * [key] is the second that tells the story best: it is what you see with reduced motion. What comes before [from] plays only once.
 */
enum class Actor(val key: Float, private val from: Float = 0f) {
    /** The teenager who types with both thumbs. The website has him too. */
    Teen(3.3f),

    /** The grandmother who types slowly, and checks what she wrote. The website has her too. */
    Gran(5f),

    /** A grandfather holds his magnifying glass over the messages that go by, and finds the one that asks for a code. */
    Spot(5.4f),

    /** A teenager types an answer, reads a calm note, and takes his words back. */
    Nudge(4.6f),

    /** A grandmother thinks about what she can do, and presses the tick. */
    Choose(5.1f),

    /** The boy presses a switch, and the lamp comes on for good. */
    Lamp(2.7f, from = 4f),
    ;

    internal val file = "people/${name.lowercase()}.json"

    /** Reads the file, or finds it where it was left. Takes a moment, so not on the main thread. */
    fun load(context: Context): LottieComposition? = kept[this]
        ?: LottieCompositionFactory.fromJsonInputStreamSync(context.assets.open(file), null).value?.also { kept.put(this, it) }

    /** How far into the file we are after so many [seconds]. */
    internal fun progress(seconds: Float, length: Float) = (if (seconds < length) seconds else from + (seconds - length) % (length - from)) / length

    internal companion object {
        val kept = LruCache<Actor, LottieComposition>(8)
    }
}

/** Plays [actor] over and over while somebody can see it. */
@Composable
fun Acting(actor: Actor, modifier: Modifier = Modifier, active: Boolean = true) {
    val context = LocalContext.current
    val scene by produceState(Actor.kept[actor], actor) { if (value == null) value = withContext(Dispatchers.IO) { actor.load(context) } }
    val still = LocalReducedMotion.current
    var seen by remember { mutableStateOf(false) }
    val seconds = rememberClock(scene != null && active && seen && !still)
    val grain = remember { ShaderBrush(ImageShader(grain.asImageBitmap(), TileMode.Repeated, TileMode.Repeated)) }
    Box(
        modifier.onGloballyPositioned { seen = it.boundsInWindow() != Rect.Zero }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(grain, blendMode = BlendMode.SrcAtop)   // the paper of the painted pictures, on the people only
            },
    ) {
        LottieAnimation(scene, { scene?.let { actor.progress(if (still) actor.key else seconds.floatValue, it.duration / 1000) } ?: 0f }, Modifier.fillMaxSize())
    }
}

/** Reads the next picture while this one is on the screen, so that nobody sees an empty page. */
@Composable
fun Rehearse(vararg actors: Actor) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { actors.forEach { it.load(context) } } }
}

private val grain: Bitmap by lazy {
    val chance = Random(7)
    val dots = IntArray(GRAIN * GRAIN) {
        val much = chance.nextInt(-15, 16)
        if (much < 0) -much shl 24 else much shl 24 or 0xFFFFFF
    }
    Bitmap.createBitmap(dots, GRAIN, GRAIN, Bitmap.Config.ARGB_8888)
}
private const val GRAIN = 192

/** Seconds that only pass while [running]. */
@Composable
private fun rememberClock(running: Boolean): FloatState {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val before = seconds.floatValue
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { seconds.floatValue = before + (it - start) / 1000f }
    }
    return seconds
}
