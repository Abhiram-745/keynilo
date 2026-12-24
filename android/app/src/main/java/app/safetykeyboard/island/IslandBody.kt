package app.safetykeyboard.island

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.ui.art.AdviceIcon
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.pressable
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where the middle of the camera is, from the top, and how big it is. */
data class Camera(val middle: Dp, val size: Dp)

/** The top of the screen. [bar] is the height of the strip with the clock. */
data class Place(val width: Dp, val bar: Dp, val camera: Camera?)

class IslandActions(val open: (Note) -> Unit = {}, val dismiss: () -> Unit = {}, val recall: () -> Unit = {})

/** Where the island is heading. The springs in [IslandBody] take it there. */
internal data class Form(val width: Dp, val height: Dp, val top: Dp, val corner: Dp)

private val Pill = 36.dp
private val Drop = 48.dp

/** Air around the island in its window, because springs shoot past the end a little. */
private val Swing = 10.dp

/** [words] is how high the open island has to be for what it says. */
internal fun Place.form(face: Face, words: Dp): Form {
    val hole = camera?.size?.plus(4.dp) ?: 0.dp
    val middle = camera?.middle ?: (bar / 2)
    val pillTop = (middle - Pill / 2).coerceAtLeast(4.dp)
    return when (face) {
        Face.Hidden -> Form(hole, hole, (middle - hole / 2).coerceAtLeast(0.dp), hole / 2)
        is Face.Checking, is Face.Fine -> Form((camera?.size ?: 20.dp) + 116.dp, Pill, pillTop, Pill / 2)
        is Face.Noticed -> Form((camera?.size ?: 20.dp) + 128.dp, Pill, pillTop, Pill / 2)
        is Face.Speaking -> Form(openWidth, words, min(pillTop, 8.dp), 36.dp)
        is Face.Waiting -> Form(Drop, Drop, bar + 6.dp, Drop / 2)
    }
}

private val Place.openWidth: Dp get() = (width - 16.dp).coerceAtMost(400.dp)

/**
 * The island itself: one black shape that never blinks out and in again, but flows from one form into the next. Width and
 * height ride on springs of their own, so it stretches on the way, and what is written in it comes into focus as it lands.
 *
 * [onRoom] says how big a window it needs right now, and [onGone] that it has gone back into the camera.
 */
@Composable
fun IslandBody(face: Face, place: Place, actions: IslandActions, modifier: Modifier = Modifier, onRoom: (DpSize) -> Unit = {}, onGone: () -> Unit = {}) {
    val still = LocalReducedMotion.current
    val density = LocalDensity.current
    var born by remember { mutableStateOf(still) }
    LaunchedEffect(Unit) { born = true }
    var words by remember { mutableStateOf(place.bar + 150.dp) }
    val to = place.form(if (born) face else Face.Hidden, words)
    val opens = face is Face.Speaking

    fun ride(damping: Float, stiffness: Float): AnimationSpec<Dp> = if (still) snap() else spring(damping, stiffness, .1.dp)
    val wide by animateDpAsState(to.width, if (opens) ride(.74f, 360f) else ride(.8f, 420f), label = "width")
    val high by animateDpAsState(to.height, if (opens) ride(.78f, 290f) else ride(.86f, 460f), label = "height")
    val top by animateDpAsState(to.top, ride(.82f, 380f), label = "top")
    val corner by animateDpAsState(to.corner, ride(1f, 380f), label = "corner")

    // The window grows before the island does, and shrinks after it.
    val room = DpSize(to.width + Swing * 2, to.top + to.height + Swing)
    var had by remember { mutableStateOf(room) }
    LaunchedEffect(room) {
        val both = DpSize(max(room.width, had.width), max(room.height, had.height))
        had = both
        onRoom(both)
        if (!still) delay(650)
        had = room
        onRoom(room)
    }

    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(face, born) {
        if (!born || face != Face.Hidden) return@LaunchedEffect
        if (!still) delay(650)   // the way back into the camera
        gone()
    }

    // A finger can throw it up and out of the way, or pull it a little, and it springs back.
    var pull by remember { mutableFloatStateOf(0f) }
    val back = remember { Animatable(0f) }
    val held = with(density) { (if (pull != 0f) pull else back.value).toDp() }
    val throwAway = with(density) { 28.dp.toPx() }
    val drags = face is Face.Speaking || face is Face.Waiting

    Box(modifier.fillMaxSize(), Alignment.TopCenter) {
        Box(
            Modifier
                .offset { IntOffset(0, (top + min(held, 0.dp)).roundToPx()) }
                .requiredSize(wide.coerceAtLeast(0.dp), (high + max(held, 0.dp) * .3f).coerceAtLeast(0.dp))
                .draggable(
                    rememberDraggableState { pull += it * if (pull + it > 0) .5f else 1f }, Orientation.Vertical, enabled = drags,
                    onDragStopped = { speed ->
                        val up = pull < -throwAway || speed < -900f
                        back.snapTo(pull)
                        pull = 0f
                        if (up) actions.dismiss()
                        launch { back.animateTo(0f, SafetyMotion.slide()) }
                    },
                )
                .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
                .background(Color.Black)
                // On a dark app the edge would be lost without a trace of light on it.
                .border(1.dp, Color.White.copy(alpha = if (face == Face.Hidden) 0f else .14f), RoundedCornerShape(corner.coerceAtLeast(0.dp))),
            Alignment.TopCenter,
        ) {
            AnimatedContent(
                if (born) face else Face.Hidden, Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter, label = "island",
                contentKey = { it.size }, transitionSpec = { if (still) fadeIn(snap()) togetherQuickly fadeOut(snap()) else comeIntoFocus() },
            ) { now ->
                Box(Modifier.fillMaxSize().focusing(this, still), Alignment.TopCenter) {
                    when (now) {
                        Face.Hidden -> Unit
                        is Face.Checking, is Face.Fine, is Face.Noticed -> Small(now, place)
                        is Face.Speaking -> Open(now.note, place, actions, Modifier.onSizeChanged { words = with(density) { it.height.toDp() } })
                        is Face.Waiting -> Resting(actions)
                    }
                }
            }
        }
    }
}

/** Faces of the same size share one layout, so that only the ring in it changes. */
private val Face.size: Int get() = when (this) {
    Face.Hidden -> 0
    is Face.Checking, is Face.Fine, is Face.Noticed -> 1
    is Face.Speaking -> 2
    is Face.Waiting -> 3
}

private infix fun androidx.compose.animation.EnterTransition.togetherQuickly(out: androidx.compose.animation.ExitTransition) = ContentTransform(this, out, sizeTransform = null)

private fun AnimatedContentTransitionScope<Face>.comeIntoFocus(): ContentTransform {
    val origin = TransformOrigin(.5f, 0f)
    return (fadeIn(tween(240, 90)) + scaleIn(spring(.8f, 320f), .82f, origin)) togetherQuickly (fadeOut(tween(110)) + scaleOut(tween(160), .9f, origin))
}

/** Out of focus on the way in and out. Android 11 and earlier cannot blur, and only fade. */
@Composable
private fun Modifier.focusing(page: AnimatedVisibilityScope, still: Boolean): Modifier {
    if (still || Build.VERSION.SDK_INT < 31) return this
    val blur by page.transition.animateFloat({ tween(280) }, label = "focus") { if (it == EnterExitState.Visible) 0f else 12f }
    return graphicsLayer { renderEffect = if (blur > .1f) BlurEffect(blur.dp.toPx(), blur.dp.toPx(), TileMode.Decal) else null }
}

// ── Small ─────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun Small(face: Face, place: Place) {
    val says = when (face) {
        is Face.Noticed -> "Something looks off"
        is Face.Fine -> "Looks fine"
        else -> "Checking a message"
    }
    Row(
        Modifier.requiredWidth(place.form(face, 0.dp).width).height(Pill).padding(horizontal = 7.dp).clearAndSetSemantics {
            contentDescription = says
            if (face is Face.Noticed) liveRegion = LiveRegionMode.Polite   // not for every message that is fine
        },
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp), Alignment.Center) { Mascot(Modifier.height(21.dp), alive = false) }
        Crossfade(face, animationSpec = tween(180), label = "status") {
            when (it) {
                is Face.Checking -> Ring(it.kind)
                is Face.Fine -> Tick()
                is Face.Noticed -> Dot(it.note.calm)
                else -> Unit
            }
        }
    }
}

/** A ring that runs round what is being checked. */
@Composable
private fun Ring(kind: Kind) {
    val still = LocalReducedMotion.current
    val turn = if (still) 0f else rememberInfiniteTransition(label = "ring").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "turn").value
    Box(Modifier.size(22.dp), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val line = 2.dp.toPx()
            val box = Size(size.width - line, size.height - line)
            drawArc(SafetyColor.Green.copy(alpha = .25f), 0f, 360f, false, Offset(line / 2, line / 2), box, style = Stroke(line))
            drawArc(SafetyColor.Green, turn - 90f, 100f, false, Offset(line / 2, line / 2), box, style = Stroke(line, cap = StrokeCap.Round))
        }
        val icon = when (kind) {
            Kind.Mail -> Envelope
            Kind.Chat -> SafetyIcons.Chat
            Kind.Other -> SafetyIcons.Bell
        }
        Icon(icon, null, Modifier.size(11.dp), SafetyColor.White)
    }
}

/** The ring closes, and a tick draws itself in it. */
@Composable
private fun Tick() {
    val still = LocalReducedMotion.current
    val drawn = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(360, 60, SafetyMotion.Emphasised)) }
    Canvas(Modifier.size(22.dp)) {
        drawCircle(SafetyColor.Green)
        val whole = Path().apply {
            moveTo(size.width * .28f, size.height * .52f)
            lineTo(size.width * .44f, size.height * .67f)
            lineTo(size.width * .73f, size.height * .36f)
        }
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * drawn.value, part, true)
        drawPath(part, SafetyColor.Forest, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Yellow and never red. Somebody in distress gets a heart instead. */
@Composable
private fun Dot(calm: Boolean) = Box(Modifier.size(22.dp).background(if (calm) SafetyColor.Green else SafetyColor.Yellow, CircleShape), Alignment.Center) {
    if (calm) Icon(SafetyIcons.HeartFilled, null, Modifier.size(13.dp), SafetyColor.Forest)
    else Canvas(Modifier.size(22.dp)) {
        val line = 2.6.dp.toPx()
        drawLine(SafetyColor.Forest, Offset(center.x, size.height * .27f), Offset(center.x, size.height * .54f), line, StrokeCap.Round)
        drawCircle(SafetyColor.Forest, line * .58f, Offset(center.x, size.height * .73f))
    }
}

// ── Open ──────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun Open(note: Note, place: Place, actions: IslandActions, modifier: Modifier) {
    val top = place.form(Face.Speaking(note), 0.dp).top
    val scale = LocalDensity.current.fontScale
    val sideBySide = !LocalLargerText.current && place.openWidth / scale >= 300.dp
    Column(
        // As high as it needs, whatever the shape around it is doing at the moment. Nothing sits under the clock and the camera.
        Modifier.wrapContentHeight(Alignment.Top, unbounded = true).requiredWidth(place.openWidth).then(modifier)
            .semantics { dismiss { actions.dismiss(); true } }
            .padding(start = 18.dp, end = 18.dp, top = (place.bar - top + 6.dp).coerceAtLeast(18.dp), bottom = 18.dp),
    ) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).background(Color(0xFFF2F5EE), CircleShape), Alignment.Center) {
                AdviceIcon(note.alert?.let { Explain.category(it.verdict).icon } ?: SafetyIcons.ShieldCheck, 46.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(note.title, style = SafetyType.titleLarge, color = SafetyColor.White)
                Spacer(Modifier.height(2.dp))
                Text(note.about, style = SafetyType.bodySmall, color = Color(0xFFC2CABB))
            }
        }
        Spacer(Modifier.height(16.dp))
        if (sideBySide) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Choices(note, actions, Modifier.weight(1f)) }
        else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Choices(note, actions, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun Choices(note: Note, actions: IslandActions, modifier: Modifier) {
    if (note.alert != null) SafetyButton("See why", modifier, small = true) { actions.open(note) }
    SafetyButton(if (note.alert != null) "Not now" else "Got it", modifier, if (note.alert != null) ButtonKind.OnDark else ButtonKind.Primary, small = true, onClick = actions.dismiss)
}

@Composable
private fun Resting(actions: IslandActions) = Box(
    Modifier.requiredSize(Drop).pressable(CircleShape, label = "Open", onClick = actions.recall).semantics { contentDescription = "A message looked off" },
    Alignment.Center,
) {
    Mascot(Modifier.height(28.dp), alive = false)
    Box(Modifier.align(Alignment.TopEnd).offset((-9).dp, 9.dp).size(12.dp).background(SafetyColor.Yellow, CircleShape).border(2.dp, Color.Black, CircleShape))
}

private val Envelope: ImageVector by lazy {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        for (path in listOf("M5 5H19A2 2 0 0 1 21 7V17A2 2 0 0 1 19 19H5A2 2 0 0 1 3 17V7A2 2 0 0 1 5 5Z", "M3.6 7L12 13.2L20.4 7")) addPath(
            addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
