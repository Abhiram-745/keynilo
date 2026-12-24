package app.safetykeyboard.island

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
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
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.PathOperation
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
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import app.safetykeyboard.advice.Explain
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class IslandActions(val open: (Note) -> Unit = {}, val dismiss: () -> Unit = {}, val recall: () -> Unit = {})

private val Drop = 46.dp

/** Air around the island in its window: springs shoot past the end a little, and the open island has a shadow. */
private val Swing = 14.dp
private val Shadow = 30.dp

/** How much of the window the island needs, measured from [Place.axis], or from the side of the screen when the camera is in a corner. */
private fun Place.room(face: Face, rests: Boolean, words: Dp): DpSize {
    val form = form(face, rests, words)
    val air = if (face == Face.Hidden) 0.dp else Swing
    val below = if (face is Face.Speaking) Shadow else air
    val wide = if (fit == Fit.Corner) (if (left) form.x + form.width / 2 else width - form.x + form.width / 2) + air else form.width + (air + (form.x - axis).let { if (it < 0.dp) -it else it }) * 2
    val high = if (face is Face.Waiting && hasDrop) dropTop + Drop + air else form.bottom + below
    return DpSize(min(wide, width).coerceAtLeast(if (face is Face.Waiting && hasDrop) Drop + air * 2 else 0.dp), high)
}

/**
 * The island itself: one black shape that never blinks out and in again, but flows from one form into the next. Width and
 * height ride on springs of their own, so it stretches on the way, and what is written in it comes into focus as it lands.
 *
 * [rests] keeps it around the camera when there is nothing to say. [onScreen] when it is drawn on a whole screen, as in the
 * preview, and not in a window of its own. [onRoom] says how big that window has to be right now, and [onGone] that the island
 * has gone back into the camera.
 */
@Composable
fun IslandBody(
    face: Face,
    place: Place,
    actions: IslandActions,
    modifier: Modifier = Modifier,
    rests: Boolean = false,
    onScreen: Boolean = false,
    onRoom: (DpSize) -> Unit = {},
    onGone: () -> Unit = {},
) {
    val still = LocalReducedMotion.current
    val density = LocalDensity.current
    val stays = rests && place.canRest
    var born by remember { mutableStateOf(still) }
    LaunchedEffect(Unit) { born = true }
    var words by remember { mutableStateOf(place.wordsFrom + 150.dp) }
    val shownFace = if (born) face else Face.Hidden
    val to = place.form(shownFace, stays && born, words)
    val opens = face is Face.Speaking

    fun ride(damping: Float, stiffness: Float): AnimationSpec<Dp> = if (still) snap() else spring(damping, stiffness, .1.dp)
    val wide by animateDpAsState(to.width, if (opens) ride(.72f, 330f) else ride(.78f, 400f), label = "width")
    val high by animateDpAsState(to.height, if (opens) ride(.76f, 260f) else ride(.84f, 430f), label = "height")
    val top by animateDpAsState(to.top, ride(.84f, 380f), label = "top")
    val middle by animateDpAsState(to.x, ride(.84f, 380f), label = "middle")
    val corner by animateDpAsState(to.corner, ride(1f, 340f), label = "corner")
    val open by animateFloatAsState(if (opens) 1f else 0f, if (still) snap() else tween(320), label = "open")
    val rim by animateFloatAsState(if (shownFace == Face.Hidden) 0f else 1f, if (still) snap() else tween(240), label = "rim")
    val falls = shownFace is Face.Waiting && place.hasDrop
    val fall by animateFloatAsState(if (falls) 1f else 0f, if (still) snap() else if (falls) spring(.58f, 170f) else spring(.9f, 420f), label = "drop")

    // A nod: it swells for a moment when there is an answer.
    val nod = remember { Animatable(0f) }
    LaunchedEffect(shownFace) {
        if (still || shownFace !is Face.Fine && shownFace !is Face.Noticed) return@LaunchedEffect
        nod.animateTo(1f, tween(110))
        nod.animateTo(0f, spring(.42f, 420f))
    }

    // The window grows before the island does, and shrinks after it.
    val room = place.room(face, stays, words)
    var had by remember { mutableStateOf(room) }
    LaunchedEffect(room) {
        val both = DpSize(max(room.width, had.width), max(room.height, had.height))
        had = both
        onRoom(both)
        if (!still) delay(750)
        had = room
        onRoom(room)
    }
    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(face, born, rests, place) {
        if (!born || stays || face != Face.Hidden) return@LaunchedEffect
        if (!still) delay(750)   // the way back into the camera
        gone()
    }

    // A finger can throw it up and out of the way, or pull it a little, and it springs back.
    var pull by remember { mutableFloatStateOf(0f) }
    val back = remember { Animatable(0f) }
    val throwAway = with(density) { 28.dp.toPx() }
    fun Density.held() = (if (pull != 0f) pull else back.value).toDp()
    val drag = Modifier.draggable(
        rememberDraggableState { pull += it * if (pull + it > 0) .4f else 1f }, Orientation.Vertical, enabled = opens || face is Face.Waiting,
        onDragStopped = { speed ->
            val up = pull < -throwAway || speed < -900f
            back.snapTo(pull)
            pull = 0f
            if (up) actions.dismiss()
            launch { back.animateTo(0f, SafetyMotion.slide()) }
        },
    )

    /** From a place on the screen to one in this window, which is [across] pixels wide. */
    fun Density.here(x: Dp, across: Float): Float = when {
        onScreen -> x.toPx()
        place.fit == Fit.Corner && place.left -> x.toPx()
        place.fit == Fit.Corner -> across - (place.width - x).toPx()
        else -> across / 2 + (x - place.axis).toPx()
    }
    fun Density.box(across: Float): Rect {
        val held = held()
        val w = (wide + 9.dp * nod.value).coerceAtLeast(0.dp).toPx()
        val h = (high + max(held, 0.dp) * .5f).coerceAtLeast(0.dp).toPx()
        val x = here(middle, across)
        val y = (top + min(held, 0.dp)).toPx()
        return Rect(x - w / 2, y, x + w / 2, y + h)
    }

    /** The middle of the drop. It starts inside the island and falls out of it. */
    fun Density.dropAt(across: Float): Offset {
        val from = (top + high / 2).toPx()
        val held = if (falls) held().toPx() else 0f
        return Offset(here(if (place.fit == Fit.Free) place.width / 2 else place.axis, across), from + ((place.dropTop + Drop / 2).toPx() - from) * fall + held)
    }

    val whole = remember { Path() }
    val part = remember { Path() }
    val shade = remember { Paint().apply { asFrameworkPaint().apply { isAntiAlias = true; color = android.graphics.Color.BLACK } } }
    Box(
        modifier.fillMaxSize().drawBehind {
            val box = box(size.width)
            whole.rewind()
            whole.smoothBox(box, corner.coerceAtLeast(0.dp).toPx(), if (place.notch) 10.dp.toPx() * rim else 0f)
            if (fall > .01f) {
                val drop = dropAt(size.width)
                val radius = Drop.toPx() / 2 * (.35f + .65f * fall).coerceAtMost(1.04f)
                // It has snapped before the drop comes to rest.
                val reach = min(13.dp, place.dropTop - to.bottom - 2.dp)
                // Joined, not laid on top of each other: that would leave a seam, or a hole.
                part.rewind()
                part.addOval(Rect(drop, radius))
                whole.op(whole, part, PathOperation.Union)
                if (box.width > radius * 2 && reach > 0.dp) {
                    part.rewind()
                    part.neck(drop.x, box.bottom, drop, radius, reach.toPx())
                    whole.op(whole, part, PathOperation.Union)
                }
            }
            if (open > 0f) {
                shade.asFrameworkPaint().apply { alpha = (80 * open).toInt(); maskFilter = BlurMaskFilter(14.dp.toPx(), BlurMaskFilter.Blur.NORMAL) }
                drawIntoCanvas { canvas -> translate(top = 6.dp.toPx()) { canvas.drawPath(whole, shade) } }
            }
            drawPath(whole, Color.Black)
            // Light from below along the edge, as on glass. At rest there is none, so that the camera and the island are one.
            if (rim > 0f) drawPath(
                whole, Brush.verticalGradient(0f to Color.White.copy(alpha = .05f * rim), 1f to Color.White.copy(alpha = (.16f + .14f * open) * rim), startY = box.top, endY = box.bottom),
                style = Stroke(1.dp.toPx()),
            )
        },
    ) {
        Box(
            Modifier.layout { measurable, room ->
                val box = box(room.maxWidth.toFloat())
                val inside = measurable.measure(Constraints.fixed(box.width.roundToInt().coerceAtLeast(0), box.height.roundToInt().coerceAtLeast(0)))
                layout(room.maxWidth, room.maxHeight) { inside.place(box.left.roundToInt(), box.top.roundToInt()) }
            }.then(drag).clip(SmoothShape(corner.coerceAtLeast(0.dp))),
        ) {
            AnimatedContent(
                shownFace, Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter, label = "island",
                contentKey = { place.layout(it) }, transitionSpec = { if (still) fadeIn(snap()) togetherQuickly fadeOut(snap()) else comeIntoFocus() },
            ) { now ->
                Box(Modifier.fillMaxSize().focusing(this, still), Alignment.TopCenter) {
                    when (place.layout(now)) {
                        Layout.Empty -> Unit
                        Layout.Beside -> Beside(now, place)
                        Layout.Below -> Below(now, place, actions)
                        Layout.Open -> Open((now as Face.Speaking).note, place, to, actions, this@AnimatedContent, Modifier.onSizeChanged { words = with(density) { it.height.toDp() } })
                    }
                }
            }
        }
        if (falls || fall > .05f) Box(
            Modifier.layout { measurable, room ->
                val at = dropAt(room.maxWidth.toFloat())
                val drop = measurable.measure(Constraints.fixed(Drop.roundToPx(), Drop.roundToPx()))
                layout(room.maxWidth, room.maxHeight) { drop.place((at.x - drop.width / 2).roundToInt(), (at.y - drop.height / 2).roundToInt()) }
            }.then(drag).graphicsLayer { alpha = ((fall - .4f) * 2.4f).coerceIn(0f, 1f) },
        ) { Resting(actions) }
    }
}

private enum class Layout { Empty, Beside, Below, Open }

/** Faces with the same layout share it, so that only the ring in it changes. */
private fun Place.layout(face: Face): Layout = when (face) {
    Face.Hidden -> Layout.Empty
    is Face.Speaking -> Layout.Open
    is Face.Waiting -> if (hasDrop) Layout.Empty else Layout.Below
    else -> if (hasDrop) Layout.Beside else Layout.Below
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

private fun Modifier.says(face: Face) = clearAndSetSemantics {
    contentDescription = when (face) {
        is Face.Noticed, is Face.Waiting -> "Something looks off"
        is Face.Fine -> "Looks fine"
        else -> "Checking a message"
    }
    if (face is Face.Noticed) liveRegion = LiveRegionMode.Polite   // not for every message that is fine
}

/** One picture on each side of the camera. */
@Composable
private fun Beside(face: Face, place: Place) {
    val glyph = place.glyph
    Row(
        Modifier.fillMaxSize().says(face).padding(horizontal = if (place.fit == Fit.Notch) 8.dp else 7.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Box(Modifier.size(glyph), Alignment.Center) { Mascot(Modifier.height(glyph), alive = false, whole = false) }
        Status(face, glyph)
    }
}

/** Under the camera, where there is no room beside it. This one can be tapped. */
@Composable
private fun Below(face: Face, place: Place, actions: IslandActions) {
    val waits = face is Face.Waiting
    Box(Modifier.fillMaxSize().then(if (waits) Modifier.pressable(RectangleShape, label = "Open", onClick = actions.recall).semantics { contentDescription = "A message looked off" } else Modifier.says(face)), Alignment.BottomCenter) {
        Row(Modifier.height(44.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            if (place.fit == Fit.WideNotch) Mascot(Modifier.height(26.dp), alive = false, whole = false)
            Status(face, 26.dp)
        }
    }
}

@Composable
private fun Status(face: Face, size: Dp) = AnimatedContent(
    face, label = "status", contentKey = { if (it is Face.Waiting) Face.Noticed::class else it::class },
    transitionSpec = { (fadeIn(tween(120)) + scaleIn(spring(.5f, 420f), .4f)) togetherQuickly (fadeOut(tween(90)) + scaleOut(tween(120), .5f)) },
) {
    when (it) {
        is Face.Checking -> Ring(it.kind, size)
        is Face.Fine -> Tick(size)
        is Face.Noticed -> Dot(it.note.calm, size)
        is Face.Waiting -> Dot(it.note.calm, size)
        else -> Unit
    }
}

/** A ring that runs round what is being checked. */
@Composable
private fun Ring(kind: Kind, size: Dp) {
    val still = LocalReducedMotion.current
    val turn = if (still) 0f else rememberInfiniteTransition(label = "ring").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "turn").value
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val line = 2.dp.toPx()
            val box = Size(this.size.width - line, this.size.height - line)
            drawArc(SafetyColor.Green.copy(alpha = .25f), 0f, 360f, false, Offset(line / 2, line / 2), box, style = Stroke(line))
            drawArc(SafetyColor.Green, turn - 90f, 100f, false, Offset(line / 2, line / 2), box, style = Stroke(line, cap = StrokeCap.Round))
        }
        val icon = when (kind) {
            Kind.Mail -> Envelope
            Kind.Chat -> SafetyIcons.Chat
            Kind.Other -> SafetyIcons.Bell
        }
        Icon(icon, null, Modifier.size(size * .52f), SafetyColor.White)
    }
}

/** The ring closes, and a tick draws itself in it. */
@Composable
private fun Tick(size: Dp) {
    val still = LocalReducedMotion.current
    val drawn = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(360, 60, SafetyMotion.Emphasised)) }
    Canvas(Modifier.size(size)) {
        val size = this.size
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
private fun Dot(calm: Boolean, size: Dp) = Box(Modifier.size(size).background(if (calm) SafetyColor.Green else SafetyColor.Yellow, CircleShape), Alignment.Center) {
    if (calm) Icon(SafetyIcons.HeartFilled, null, Modifier.size(size * .6f), SafetyColor.Forest)
    else Canvas(Modifier.size(size)) {
        val size = this.size
        val line = size.width * .12f
        drawLine(SafetyColor.Forest, Offset(center.x, size.height * .27f), Offset(center.x, size.height * .54f), line, StrokeCap.Round)
        drawCircle(SafetyColor.Forest, line * .58f, Offset(center.x, size.height * .73f))
    }
}

// ── Open ──────────────────────────────────────────────────────────────────────────────────────────

/** Each part follows the one before it by a blink, and rises into place. */
@Composable
private fun Modifier.rising(page: AnimatedVisibilityScope, order: Int): Modifier {
    if (LocalReducedMotion.current) return this
    val left by page.transition.animateFloat({ if (targetState == EnterExitState.Visible) spring(.74f, 300f - 45f * order) else snap() }, label = "rise") { if (it == EnterExitState.PreEnter) 1f else 0f }
    return graphicsLayer {
        translationY = left * (14 + 10 * order).dp.toPx()
        scaleX = 1 - .06f * left
        scaleY = scaleX
        alpha = (1 - left * .9f).coerceIn(0f, 1f)
    }
}

@Composable
private fun Open(note: Note, place: Place, form: Form, actions: IslandActions, page: AnimatedVisibilityScope, modifier: Modifier) {
    val scale = LocalDensity.current.fontScale
    val sideBySide = !LocalLargerText.current && form.width / scale >= 300.dp
    val icon = note.alert?.let { Explain.category(it.verdict).icon } ?: SafetyIcons.ShieldCheck
    Column(
        // As high as it needs, whatever the shape around it is doing at the moment. Nothing sits under the clock and the camera.
        Modifier.wrapContentHeight(Alignment.Top, unbounded = true).requiredWidth(place.form(Face.Speaking(note), false, 0.dp).width).then(modifier)
            .semantics { dismiss { actions.dismiss(); true } }
            .padding(start = 20.dp, end = 20.dp, top = (place.wordsFrom - place.form(Face.Speaking(note), false, 0.dp).top).coerceAtLeast(20.dp), bottom = 20.dp),
    ) {
        Row(Modifier.rising(page, 0).fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(62.dp, 68.dp)) {
                Mascot(Modifier.height(64.dp), whole = false)
                Box(Modifier.align(Alignment.BottomEnd).size(30.dp).background(Color.Black, CircleShape).padding(3.dp).background(if (note.calm) SafetyColor.Green else SafetyColor.Yellow, CircleShape), Alignment.Center) {
                    Icon(if (note.calm) SafetyIcons.HeartFilled else icon, null, Modifier.size(15.dp), SafetyColor.Forest)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(note.app, style = SafetyType.labelMedium, color = Color(0xFF9FE870))
                Text(note.title, style = SafetyType.titleLarge, color = SafetyColor.White)
                Text(note.about, style = SafetyType.bodySmall, color = Color(0xFFC2CABB))
            }
        }
        Spacer(Modifier.height(18.dp))
        if (sideBySide) Row(Modifier.rising(page, 1), Arrangement.spacedBy(10.dp)) { Choices(note, actions, Modifier.weight(1f)) }
        else Column(Modifier.rising(page, 1), Arrangement.spacedBy(10.dp)) { Choices(note, actions, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun Choices(note: Note, actions: IslandActions, modifier: Modifier) {
    if (note.alert != null) SafetyButton("See why", modifier, small = true) { actions.open(note) }
    SafetyButton(if (note.alert != null) "Not now" else "Got it", modifier, if (note.alert != null) ButtonKind.OnDark else ButtonKind.Primary, small = true, onClick = actions.dismiss)
}

/** The drop under the camera. */
@Composable
private fun Resting(actions: IslandActions) = Box(
    Modifier.fillMaxSize().pressable(CircleShape, label = "Open", onClick = actions.recall).semantics { contentDescription = "A message looked off" },
    Alignment.Center,
) {
    Box {
        Mascot(Modifier.height(29.dp), alive = false, whole = false)
        Box(Modifier.align(Alignment.TopEnd).offset(5.dp, (-3).dp).size(13.dp).background(SafetyColor.Yellow, CircleShape).border(2.dp, Color.Black, CircleShape))
    }
}

private val Envelope: ImageVector by lazy {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        for (path in listOf("M5 5H19A2 2 0 0 1 21 7V17A2 2 0 0 1 19 19H5A2 2 0 0 1 3 17V7A2 2 0 0 1 5 5Z", "M3.6 7L12 13.2L20.4 7")) addPath(
            addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
