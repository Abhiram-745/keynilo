package app.safetykeyboard.ui.art

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * People who are drawn in parts and move at their joints. They are Lottie files, drawn and animated in landing/art/people/.
 * [key] is the second that tells the story best: it is what you see with reduced motion.
 */
enum class Actor(val key: Float) {
    /** A grandfather holds his magnifying glass over the messages that go by, and finds the one that asks for a code. */
    Spot(5.4f),

    /** A teenager types an answer, reads a calm note, and takes his words back. */
    Nudge(4.6f),

    /** A grandmother thinks about what she can do, and presses the tick. */
    Choose(5.1f),
    ;

    internal val file = "people/${name.lowercase()}.json"

    /** Reads the file, or finds it where it was left. Takes a moment, so not on the main thread. */
    fun load(context: Context): LottieComposition? = kept[this]
        ?: LottieCompositionFactory.fromJsonInputStreamSync(context.assets.open(file), null).value?.also { kept.put(this, it) }

    internal companion object {
        val kept = LruCache<Actor, LottieComposition>(6)
    }
}

/** Plays [actor] over and over while somebody can see it. */
@Composable
fun Acting(actor: Actor, modifier: Modifier = Modifier, active: Boolean = true) {
    val context = LocalContext.current
    val scene by produceState(Actor.kept[actor], actor) { if (value == null) value = withContext(Dispatchers.IO) { actor.load(context) } }
    val still = LocalReducedMotion.current
    var seen by remember { mutableStateOf(false) }
    val progress by animateLottieCompositionAsState(scene, isPlaying = active && seen && !still, restartOnPlay = false, iterations = LottieConstants.IterateForever)
    val grain = remember { ShaderBrush(ImageShader(grain.asImageBitmap(), TileMode.Repeated, TileMode.Repeated)) }
    Box(
        modifier.onGloballyPositioned { seen = it.boundsInWindow() != Rect.Zero }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(grain, blendMode = BlendMode.SrcAtop)   // the paper of the painted pictures, on the people only
            },
    ) {
        LottieAnimation(scene, { scene?.takeIf { still }?.let { actor.key * 1000 / it.duration } ?: progress }, Modifier.fillMaxSize())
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
