package app.safetykeyboard.ui.art

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
 * [shape] is the width of a [Picture] by its height.
 * [key] is the second that tells the story best: it is what you see with reduced motion. What comes before [from] plays only once.
 */
enum class Actor(val key: Float, internal val shape: Float = 1f, private val from: Float = 0f) {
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

    /** The teenager and his grandfather give each other a high five. */
    Celebrate(2.2f),

    /** The people who look out for you wave, one after the other. */
    People(1f),

    /** A heart jumps out of her tea; he catches it, and gives it back. */
    Help(2.8f),

    /** The grandfather turns his key, and the door opens. */
    SignIn(4f, 454f / 608),

    /** The grandmother finds a letter in her letter box. */
    Mail(3.4f, 841f / 606),

    /** The mother puts a crooked frame straight, and the family moves in. */
    Create(4.5f, 436f / 610),

    /** The teenager pulls a key out of an envelope. */
    Invite(2.2f, 527f / 610),

    /** The family has dinner together. */
    Together(3.2f, 1008f / 573),

    /** The teenager and his mother are connected. */
    Join(4.2f, 862f / 610),

    /** An alert goes from the grandmother to the mother. */
    Alerts(2f, 1008f / 584),

    /** The grandmother holds on to her bag. For messages about money. */
    Handbag(3f, 628f / 601),

    /** The mother comforts the teenager. For unkind messages. */
    Comfort(5f, 628f / 669),

    /** The teenager shows his grandfather what he was sent. For secrets. */
    Show(5.6f, 770f / 598),

    /** The teenager presses his phone down and raises a hand: not now. */
    Wait(2.6f, 580f / 608),

    /** The grandmother doubts what a letter says. */
    Letter(3.4f, 718f / 606),

    /** The grandmother has tea: there is nothing to worry about. */
    Tea(5f, 630f / 714),

    /** The teenager writes in a diary with a lock. */
    Diary(5f, 631f / 586),

    /** The mother reads something on the bus. */
    Bus(6f, 568f / 660),

    /** The grandfather writes a number into his address book. */
    Book(5f, 662f / 640),

    /** The grandfather winds his clock, so that it keeps running. */
    Clock(3f, 499f / 716),

    /** The teenager is on a night train, without a connection. */
    Train(3f, 608f / 608),

    /** The mother puts books on a shelf. */
    Books(4.8f, 643f / 610),

    /** The grandfather and his cat are asleep. */
    Quiet(2.6f, 566f / 618),

    /** The grandmother waters her plants. */
    Garden(3.5f, 638f / 608),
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
    val there = animateFloatAsState(if (scene == null) 0f else 1f, tween(180), label = "there")   // a file that takes a moment fades in
    val still = LocalReducedMotion.current
    var seen by remember { mutableStateOf(false) }
    val seconds = rememberClock(scene != null && active && seen && !still)
    val grain = remember { ShaderBrush(ImageShader(grain.asImageBitmap(), TileMode.Repeated, TileMode.Repeated)) }
    Box(
        modifier.onGloballyPositioned { seen = it.boundsInWindow() != Rect.Zero }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = there.value
            }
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
