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
import app.safetykeyboard.ui.components.CircleButton
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import android.content.pm.PackageManager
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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import app.safetykeyboard.ui.art.Mood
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
import androidx.compose.ui.graphics.drawscope.clipPath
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
    val wide by animateDpAsState(to.width, if (opens) ride(.74f, 520f) else ride(.8f, 620f), label = "width")
    val high by animateDpAsState(to.height, if (opens) ride(.76f, 430f) else ride(.86f, 660f), label = "height")
    val top by animateDpAsState(to.top, ride(.86f, 600f), label = "top")
    val middle by animateDpAsState(to.x, ride(.86f, 600f), label = "middle")
    val corner by animateDpAsState(to.corner, ride(1f, 560f), label = "corner")
    val open by animateFloatAsState(if (opens) 1f else 0f, if (still) snap() else tween(220), label = "open")
    val rim by animateFloatAsState(if (shownFace == Face.Hidden) 0f else 1f, if (still) snap() else tween(240), label = "rim")
    // While the drop goes back in, there is no note any more.
    var lastNote by remember { mutableStateOf<Note?>(null) }
    if (shownFace is Face.Waiting) lastNote = shownFace.note
    val falls = shownFace is Face.Waiting && place.hasDrop
    val fall by animateFloatAsState(if (falls) 1f else 0f, if (still) snap() else if (falls) spring(.6f, 260f) else spring(.9f, 560f), label = "drop")

    // While it checks, a light runs round its edge. Then the whole edge lights up, green or yellow.
    val run = if (shownFace is Face.Checking && !still) rememberInfiniteTransition(label = "light").animateFloat(0f, 1f, infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart), label = "run") else null
    val glow = remember { Animatable(0f) }
    var glowing by remember { mutableStateOf(SafetyColor.Green) }
    LaunchedEffect(shownFace) {
        when (val now = shownFace) {
            is Face.Fine -> SafetyColor.Green
            is Face.Noticed -> if (now.note.calm) SafetyColor.Green else SafetyColor.Yellow
            else -> null
        }?.let {
            glowing = it
            if (still) return@let glow.snapTo(1f)
            glow.animateTo(1f, tween(130))
            // A warning may have to wait for Android's banner. Its light breathes until then, so that nobody thinks it is stuck.
            while (shownFace is Face.Noticed) {
                glow.animateTo(.35f, tween(620))
                glow.animateTo(1f, tween(420))
            }
            glow.animateTo(0f, tween(700))
        } ?: if (still) glow.snapTo(0f) else glow.animateTo(0f, tween(160))
    }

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
            // Only inside: the light belongs to the island, and on a bright page it would drown outside of it.
            if (glow.value > .01f || run != null) clipPath(whole) {
                if (glow.value > .01f) drawPath(whole, glowing.copy(alpha = glow.value.coerceAtMost(1f)), style = Stroke(4.dp.toPx()))
                if (run != null && box.width > 0) light(whole, run.value)
            }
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
                        Layout.Beside -> Beside(now, place, this@AnimatedContent)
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
        ) { lastNote?.let { Resting(it, actions) } }
    }
}

/** A comet of green light on the edge: bright in front, and thinner and darker behind. */
private fun DrawScope.light(edge: Path, at: Float) {
    val measure = PathMeasure().apply { setPath(edge, false) }
    val length = measure.length
    val piece = Path()
    val pieces = 9
    for (i in 0 until pieces) {
        val from = (at + .34f * i / pieces) % 1f * length
        val to = from + .34f * length / pieces + 1
        piece.rewind()
        measure.getSegment(from, minOf(to, length), piece, true)
        if (to > length) measure.getSegment(0f, to - length, piece, true)
        val near = (i + 1f) / pieces
        drawPath(piece, SafetyColor.Green.copy(alpha = near * near), style = Stroke((2 + 3 * near).dp.toPx(), cap = if (i == pieces - 1) StrokeCap.Round else StrokeCap.Butt))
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
    return (fadeIn(tween(170, 30)) + scaleIn(spring(.8f, 520f), .86f, origin)) togetherQuickly (fadeOut(tween(90)) + scaleOut(tween(130), .9f, origin))
}

/** Out of focus on the way in and out. Android 11 and earlier cannot blur, and only fade. */
@Composable
private fun Modifier.focusing(page: AnimatedVisibilityScope, still: Boolean): Modifier {
    if (still || Build.VERSION.SDK_INT < 31) return this
    val blur by page.transition.animateFloat({ tween(200) }, label = "focus") { if (it == EnterExitState.Visible) 0f else 12f }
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

/** The guardian on one side of the camera and what it found on the other. Both come out from behind the camera. */
@Composable
private fun Beside(face: Face, place: Place, page: AnimatedVisibilityScope) {
    val glyph = place.glyph
    Row(
        Modifier.fillMaxSize().says(face).padding(horizontal = if (place.fit == Fit.Notch) 8.dp else 6.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Box(Modifier.size(glyph).comingOut(page, 1), Alignment.Center) { Mascot(Modifier.width(glyph).reacting(face), face.mood, alive = false, whole = false) }
        Box(Modifier.comingOut(page, -1)) { Status(face, glyph) }
    }
}

/** [side] is where the camera is: 1 on the right, -1 on the left. */
@Composable
private fun Modifier.comingOut(page: AnimatedVisibilityScope, side: Int): Modifier {
    if (LocalReducedMotion.current) return this
    val left by page.transition.animateFloat({ if (targetState == EnterExitState.Visible) spring(.62f, 420f) else tween(120) }, label = "out") { if (it == EnterExitState.Visible) 0f else 1f }
    return graphicsLayer {
        translationX = side * left * size.width * 1.5f
        scaleX = 1 - .6f * left
        scaleY = scaleX
    }
}

/** It looks closely while it checks, and only smiles when there is nothing to worry about. */
private val Face.mood get() = when (this) {
    is Face.Checking -> Mood.Looking
    is Face.Noticed -> note.mood
    else -> Mood.On
}

private val Note.mood get() = if (calm) Mood.On else Mood.Careful

/** A hop when all is well, and a shake of the head when it is not. */
@Composable
private fun Modifier.reacting(face: Face): Modifier {
    if (LocalReducedMotion.current) return this
    val hop = remember { Animatable(0f) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(face::class) {
        if (face is Face.Fine) {
            hop.animateTo(1f, tween(130))
            hop.animateTo(0f, spring(.38f, 520f))
        } else if (face is Face.Noticed) {
            for (to in listOf(-13f, 11f, -7f)) turn.animateTo(to, tween(85))
            turn.animateTo(0f, spring(.5f, 420f))
        }
    }
    return graphicsLayer {
        translationY = -hop.value * size.height * .14f
        scaleX = 1 - .07f * hop.value
        scaleY = 1 + .07f * hop.value
        rotationZ = turn.value
    }
}

/** Under the camera, where there is no room beside it. This one can be tapped. */
@Composable
private fun Below(face: Face, place: Place, actions: IslandActions) {
    val waits = face is Face.Waiting
    Box(Modifier.fillMaxSize().then(if (waits) Modifier.pressable(RectangleShape, label = "Open", onClick = actions.recall).semantics { contentDescription = "A message looked off" } else Modifier.says(face)), Alignment.BottomCenter) {
        Row(Modifier.height(44.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            if (place.fit == Fit.WideNotch) Mascot(Modifier.height(26.dp), face.mood, alive = false, whole = false)
            // There is only room for one thing in a corner. For a warning that is the guardian.
            if (place.fit == Fit.Corner && (face is Face.Noticed || waits)) Watching((face as? Face.Noticed)?.note ?: (face as Face.Waiting).note, 28.dp, Modifier.reacting(face)) else Status(face, 26.dp)
        }
    }
}

@Composable
private fun Status(face: Face, size: Dp) = AnimatedContent(
    face, label = "status", contentKey = { if (it is Face.Waiting) Face.Noticed::class else it::class },
    transitionSpec = { (fadeIn(tween(120)) + scaleIn(spring(.5f, 420f), .4f)) togetherQuickly (fadeOut(tween(90)) + scaleOut(tween(120), .5f)) },
) {
    when (it) {
        is Face.Checking -> Subject(it.kind, size)
        is Face.Fine -> Tick(size)
        is Face.Noticed -> Dot(it.note.calm, size)
        is Face.Waiting -> Dot(it.note.calm, size)
        else -> Unit
    }
}

/** What is being checked. The light round the island says that it is busy. */
@Composable
private fun Subject(kind: Kind, size: Dp) = Box(Modifier.size(size), Alignment.Center) {
    val icon = when (kind) {
        Kind.Mail -> Envelope
        Kind.Chat -> SafetyIcons.Chat
        Kind.Other -> SafetyIcons.Bell
    }
    Icon(icon, null, Modifier.size(size * .78f), SafetyColor.White)
}

/** A tick draws itself. */
@Composable
private fun Tick(size: Dp) {
    val still = LocalReducedMotion.current
    val drawn = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(260, 40, SafetyMotion.Emphasised)) }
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
    val left by page.transition.animateFloat({ if (targetState == EnterExitState.Visible) spring(.74f, 480f - 60f * order) else snap() }, label = "rise") { if (it == EnterExitState.PreEnter) 1f else 0f }
    return graphicsLayer {
        translationY = left * (14 + 10 * order).dp.toPx()
        scaleX = 1 - .06f * left
        scaleY = scaleX
        alpha = (1 - left * .9f).coerceIn(0f, 1f)
    }
}

/** The whole guardian stands in it, as high as the island lets it, and holds up what the warning is about. */
@Composable
private fun Open(note: Note, place: Place, form: Form, actions: IslandActions, page: AnimatedVisibilityScope, modifier: Modifier) {
    val open = place.form(Face.Speaking(note), false, 0.dp)
    val roomy = !LocalLargerText.current && open.width / LocalDensity.current.fontScale >= 330.dp
    // As high as it needs, whatever the shape around it is doing at the moment. No words sit under the clock and the camera.
    val top = (place.wordsFrom - open.top).coerceAtLeast(18.dp)
    val card = Modifier.wrapContentHeight(Alignment.Top, unbounded = true).requiredWidth(open.width).then(modifier).semantics { dismiss { actions.dismiss(); true } }
    if (roomy) Row(card.padding(start = 10.dp, end = 18.dp), verticalAlignment = Alignment.Bottom) {
        Guardian(note, if (open.width >= 370.dp) 122.dp else 102.dp, page, Modifier.padding(bottom = 14.dp))
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f).padding(top = top, bottom = 18.dp)) {
            Words(note, page)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.rising(page, 2), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                if (note.alert == null) SafetyButton("Got it", Modifier.weight(1f), small = true, onClick = actions.dismiss)
                else {
                    SafetyButton("See why", Modifier.weight(1f), small = true) { actions.open(note) }
                    CircleButton(SafetyIcons.Close, "Not now", fill = Color(0xFF262A24), onClick = actions.dismiss)
                }
            }
        }
    } else Column(card.padding(start = 20.dp, end = 20.dp, top = top, bottom = 20.dp)) {
        Guardian(note, 84.dp, page)
        Spacer(Modifier.height(10.dp))
        Words(note, page)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.rising(page, 2), Arrangement.spacedBy(10.dp)) { Choices(note, actions, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun Words(note: Note, page: AnimatedVisibilityScope) = Column(Modifier.rising(page, 1).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val icon = appIcon(note.alert?.app)
        if (icon != null) {
            Image(icon, null, Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(6.dp))
        }
        Text(note.app, style = SafetyType.labelMedium, color = Color(0xFFC2CABB))
    }
    Spacer(Modifier.height(2.dp))
    Text(note.title, style = SafetyType.titleLarge, color = SafetyColor.White)
    Text(note.about, style = SafetyType.bodySmall, color = Color(0xFFC2CABB))
}

/** It jumps up from below, and then its sign pops out. */
@Composable
private fun Guardian(note: Note, height: Dp, page: AnimatedVisibilityScope, modifier: Modifier = Modifier) {
    val still = LocalReducedMotion.current
    val sign = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (still) return@LaunchedEffect
        delay(300)
        sign.animateTo(1f, spring(.5f, 460f))
    }
    val left by page.transition.animateFloat({ if (targetState == EnterExitState.Visible && !still) spring(.6f, 340f) else snap() }, label = "jump") { if (it == EnterExitState.PreEnter && !still) 1f else 0f }
    Box(modifier.graphicsLayer {
        transformOrigin = TransformOrigin(.5f, 1f)
        translationY = left * size.height * .8f
        scaleX = 1 - .3f * left
        scaleY = scaleX
    }) {
        Mascot(Modifier.height(height), note.mood)
        Box(
            Modifier.align(Alignment.TopEnd).offset((-3).dp, (-8).dp).graphicsLayer {
                scaleX = sign.value
                scaleY = sign.value
                rotationZ = (1 - sign.value) * -60
            }.size(36.dp).background(Color.Black, CircleShape).padding(3.dp).background(if (note.calm) SafetyColor.Green else SafetyColor.Yellow, CircleShape),
            Alignment.Center,
        ) {
            Icon(if (note.calm) SafetyIcons.HeartFilled else note.alert?.let { Explain.category(it.verdict).icon } ?: SafetyIcons.Bell, null, Modifier.size(18.dp), SafetyColor.Forest)
        }
    }
}

/** The picture of the app that the message came from, as people know it from their home screen. */
@Composable
private fun appIcon(app: String?): BitmapPainter? {
    val context = LocalContext.current
    return remember(app) {
        try {
            app?.let { BitmapPainter(context.packageManager.getApplicationIcon(it).toBitmap(72, 72).asImageBitmap()) }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }
}

@Composable
private fun Choices(note: Note, actions: IslandActions, modifier: Modifier) {
    if (note.alert != null) SafetyButton("See why", modifier, small = true) { actions.open(note) }
    SafetyButton(if (note.alert != null) "Not now" else "Got it", modifier, if (note.alert != null) ButtonKind.OnDark else ButtonKind.Primary, small = true, onClick = actions.dismiss)
}

/** The drop under the camera. */
@Composable
private fun Resting(note: Note, actions: IslandActions) = Box(
    Modifier.fillMaxSize().pressable(CircleShape, label = "Open", onClick = actions.recall).semantics { contentDescription = "A message looked off" },
    Alignment.Center,
) { Watching(note, 30.dp) }

/** The face of the guardian, with a dot because it has something to say. */
@Composable
private fun Watching(note: Note, height: Dp, modifier: Modifier = Modifier) = Box(modifier) {
    Mascot(Modifier.height(height), note.mood, whole = false)
    Box(Modifier.align(Alignment.TopEnd).offset(5.dp, (-3).dp).size(13.dp).background(if (note.calm) SafetyColor.Green else SafetyColor.Yellow, CircleShape).border(2.dp, Color.Black, CircleShape))
}

private val Envelope: ImageVector by lazy {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        for (path in listOf("M5 5H19A2 2 0 0 1 21 7V17A2 2 0 0 1 19 19H5A2 2 0 0 1 3 17V7A2 2 0 0 1 5 5Z", "M3.6 7L12 13.2L20.4 7")) addPath(
            addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
