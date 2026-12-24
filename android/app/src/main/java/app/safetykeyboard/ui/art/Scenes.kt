package app.safetykeyboard.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.safetykeyboard.R
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.PopIn
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.rememberEntrance

/** Draws a scene at its design size, or smaller if there is less room. The layers scale together. */
@Composable
fun Scene(width: Dp, height: Dp, modifier: Modifier = Modifier, align: Alignment = Alignment.Center, content: @Composable BoxScope.(scale: Float) -> Unit) {
    BoxWithConstraints(modifier, contentAlignment = align) {
        val fit = minOf(maxWidth / width, maxHeight / height, 1.35f).coerceAtMost(if (maxWidth > 600.dp) 1.35f else 1f)
        // Below a third of its size a picture is only clutter: the words need the room more.
        if (fit > .33f) Box(Modifier.size(width * fit, height * fit)) {
            // The overlays use the same coordinate space as the painted backgrounds.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { content(fit) }
        }
    }
}

@Composable
private fun Layer(@DrawableRes id: Int, modifier: Modifier = Modifier) =
    Image(painterResource(id), contentDescription = null, modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)

/** One layer that pops in around [x], [y] (fractions of the canvas), such as a figure's feet or the middle of a shield. */
@Composable
private fun Pop(@DrawableRes id: Int, at: Int, x: Float, y: Float, from: GraphicsLayerScope.(Float) -> Unit) =
    PopIn(at, Modifier.fillMaxSize(), from = {
        transformOrigin = TransformOrigin(x, y)
        from(it)
    }) { Layer(id) }

/** The two portraits enter separately. Messages travel above them, leaving a folded letter. */
@Composable
fun WelcomeScene(modifier: Modifier = Modifier) = Scene(360.dp, 306.dp, modifier) { fit ->
    LetterFlight(Modifier.fillMaxSize())
    PopIn(40, Modifier.align(Alignment.BottomStart).width(172.dp * fit), from = {
        transformOrigin = TransformOrigin(.5f, 1f)
        translationX = -size.width * .26f * it
        rotationZ = -7f * it
    }) { Image(painterResource(R.drawable.art_teen), null, Modifier.fillMaxWidth()) }
    PopIn(120, Modifier.align(Alignment.BottomEnd).width(186.dp * fit), from = {
        transformOrigin = TransformOrigin(.5f, 1f)
        translationX = size.width * .26f * it
        rotationZ = 7f * it
    }) { Image(painterResource(R.drawable.art_gran), null, Modifier.fillMaxWidth()) }
    Box(Modifier.align(Alignment.Center).offset((-6).dp * fit, (-22).dp * fit).size(104.dp * fit), Alignment.Center) {
        StarBurst(Modifier.matchParentSize(), 630)
        PopIn(405, Modifier.width(78.dp * fit), from = {
            rotationY = 70 * it
            rotationZ = -10f + 28 * it
            scaleX = 1f - it * .65f
        scaleY = scaleX
        }) { Mascot() }
    }
}

/** Pager art is prefetched. Only start the little story when its page actually becomes current. */
@Composable
fun ReadScene(modifier: Modifier = Modifier, active: Boolean = true) =
    Scene(324.dp, 307.8.dp, modifier, Alignment.BottomCenter) {
        Layer(R.drawable.art_spot)
        if (active) {
            val dots = rememberEntrance(210, tween(520))
            Canvas(Modifier.fillMaxSize()) {
                repeat(3) { i ->
                    val t = (3f * dots.value - i).coerceIn(0f, 1f)
                    drawCircle(SafetyColor.Forest, size.width * .012f * t, Offset(size.width * (.62f + i * .042f), size.height * (.49f + .01f * i)))
    }
            }
        }
    }

@Composable
fun NudgeScene(modifier: Modifier = Modifier, active: Boolean = true) =
    Scene(286.dp, 319.dp, modifier, Alignment.BottomCenter) {
        Layer(R.drawable.art_nudge)
        if (active) {
            val incoming = rememberEntrance(80, tween(245))
            val reply = rememberEntrance(290, tween(290))
            Canvas(Modifier.fillMaxSize()) {
                // The painted display leans to the left as it descends. Follow both axes.
                scale(size.width / 286f, size.height / 319f, Offset.Zero) {
                    fun bubble(x: Float, y: Float, progress: Float, mine: Boolean) {
                        val ink = if (mine) Color(0xFF126042) else Color(0xFFFFFCDE)
                        val top = y + (1f - progress) * 6f
                        val left = x - .25f * (top - y)
                        rotate(4f, Offset(left, top)) {
                            drawRoundRect(ink, Offset(left, top), Size(41f, 22f), CornerRadius(9f), alpha = progress)
                            val tail = if (mine) left + 37f else left + 3f
                            drawLine(ink, Offset(tail, top + 14f), Offset(tail, top + 22f), 5f, StrokeCap.Round, alpha = progress)
                            repeat(3) { dot ->
                                drawCircle(if (mine) Color(0xFFFFF5CB) else Color(0xFF296143), 2.3f,
                                    Offset(left + 12f + dot * 8f, top + 11f), progress)
                            }
                        }
                    }
                    bubble(212f, 135f, incoming.value, false)
                    bubble(212f, 166f, reply.value, true)
                }
            }
        }
    }

@Composable
fun ChooseScene(modifier: Modifier = Modifier, active: Boolean = true) =
    Scene(312.dp, 314.6.dp, modifier, Alignment.BottomCenter) {
        Layer(R.drawable.art_choose)
        if (!LocalReducedMotion.current) {
            val confirm = if (active) rememberEntrance(145, tween(355)) else null
            Canvas(Modifier.fillMaxSize()) {
                val t = confirm?.value ?: 0f
                if (t >= 1f) return@Canvas
                // Reveal the printed check along its two strokes, ending on the original ink.
                scale(size.width / 312f, size.height / 315f, Offset.Zero) {
                    val start = Offset(211f, 277f)
                    val bend = Offset(222f, 289f)
                    val end = Offset(245f, 264f)
                    fun uncover(a: Offset, b: Offset, fraction: Float) {
                        if (fraction < 1f) drawLine(Color(0xFFFFD131), a + (b - a) * fraction, b,
                            strokeWidth = 14f, cap = StrokeCap.Round, alpha = ((1f - fraction) * 5f).coerceAtMost(1f))
                    }
                    uncover(start, bend, t * 3f)
                    uncover(bend, end, ((t - 1f / 3f) * 1.5f).coerceAtLeast(0f))
                }
            }
        }
    }

/** 03. The phone swings into place, a chat pops up, then the key turns. */
@Composable
fun PrivacyScene(modifier: Modifier = Modifier) = Scene(270.dp, 222.dp, modifier) { fit ->
    PopIn(45, Modifier.align(Alignment.BottomStart).size(137.dp * fit, 199.dp * fit), from = {
        transformOrigin = TransformOrigin(.5f, .85f)
        rotationZ = -15f * it
        rotationY = -44f * it
        translationX = -size.width * .18f * it
    }) { SpotImage(Spot.Device, Modifier.fillMaxSize()) }
    PopIn(200, Modifier.align(Alignment.TopEnd).size(154.dp * fit, 123.dp * fit), from = {
        transformOrigin = TransformOrigin(.18f, .83f)
        rotationZ = 6f + 12f * it
        scaleX = 1f - .8f * it
        scaleY = scaleX
    }) { SpotImage(Spot.Chats, Modifier.fillMaxSize()) }
    PopIn(400, Modifier.align(Alignment.BottomEnd).offset(x = (-31).dp * fit, y = (-7).dp * fit).size(87.dp * fit), from = {
        transformOrigin = TransformOrigin(.72f, .27f)
        translationY = -size.height * .5f * it
        rotationZ = 10f - 78f * it
    }) { SpotImage(Spot.Key, Modifier.fillMaxSize()) }
}

/** A key from the Home screen lands beside the conversation. */
@Composable
internal fun PrivateMessages(modifier: Modifier = Modifier, privacyKey: @Composable () -> Unit) {
    val dark = LocalPalette.current.dark
    Box(modifier) {
        PopIn(40, Modifier.align(Alignment.TopStart).fillMaxSize(.80f), from = {
            rotationZ = 12f * it
            translationY = size.height * .2f * it
        }) {
            SpotImage(if (dark) Spot.Shield else Spot.Chats, Modifier.fillMaxSize())
        }
        Box(Modifier.align(Alignment.BottomEnd).fillMaxSize(.52f)) { privacyKey() }
    }
}

/** 04. A finger pushes the knob across, grey turns to green, and there are sparks. */
@Composable
fun TurnOnScene(modifier: Modifier = Modifier) = Scene(327.5.dp, 157.5.dp, modifier, Alignment.Center) { fit ->
    val push = rememberEntrance(470)
    val px = with(LocalDensity.current) { 1.dp.toPx() } * fit
    val on = { push.value.coerceIn(0f, 1f) }
    Layer(R.drawable.ill_turnon_track_off)
    Layer(R.drawable.ill_turnon_track_on, Modifier.graphicsLayer { alpha = on() })
    Layer(R.drawable.ill_turnon_knob, Modifier.graphicsLayer {
        transformOrigin = TransformOrigin(.796f, .323f)
        translationX = KNOB_TRAVEL * px * (push.value - 1f)
        val pressure = on() * (1f - on())
        scaleX = 1f + pressure * .68f
        scaleY = 1f - pressure * .28f
    })
    Pop(R.drawable.ill_turnon_keyboard, 80, .7f, .8f) { translationY = size.height * .19f * it }
    Pop(R.drawable.ill_turnon_hand, 120, .15f, .7f) {
        translationX = (40 * (push.value - 1f) - 34 * it) * px
        rotationZ = -9f * it + 8f * on() * (1 - on())
    }
    Pop(R.drawable.ill_turnon_sparks, 700, .796f, .323f) {
        scaleX = 1 - .7f * it
        scaleY = scaleX
    }
}

private const val KNOB_TRAVEL = 66.4f

/** Clip along the meeting palms. The two silhouettes swing from the shoulders, then lock together. */
@Composable
fun AllSetScene(modifier: Modifier = Modifier) = Scene(346.dp, 335.dp, modifier) { fit ->
    val meet = rememberEntrance(55, SafetyMotion.slide())
    val picture = Modifier.align(Alignment.BottomCenter).size(346.dp * fit, 270.7.dp * fit)
    Layer(R.drawable.art_celebrate, picture.drawWithCache {
        val left = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width * .475f, 0f)
            lineTo(size.width * .475f, size.height * .215f)
            cubicTo(size.width * .49f, size.height * .256f, size.width * .49f, size.height * .386f, size.width * .47f, size.height * .45f)
            lineTo(size.width * .47f, size.height)
            lineTo(0f, size.height)
            close()
    }
        onDrawWithContent {
            val apart = (1f - meet.value).coerceAtLeast(0f)
            if (apart < .002f) drawContent() else {
                for (side in -1..1 step 2) {
                    rotate(side * apart * 10, Offset(size.width * (.5f + side * .33f), size.height)) {
                        clipPath(left, if (side == -1) ClipOp.Intersect else ClipOp.Difference) {
                            this@onDrawWithContent.drawContent()
    }
    }
                }
            }
        }
    })
    Box(Modifier.align(Alignment.TopCenter).offset((-7).dp * fit, 10.dp * fit).size(106.dp * fit), Alignment.Center) {
        StarBurst(Modifier.matchParentSize(), 360)
        PopIn(300, Modifier.width(65.dp * fit), from = {
            translationY = size.height * .68f * it
            rotationZ = -6f + it * 23f
            scaleX = 1 - .72f * it
        scaleY = scaleX
        }) { HighFiveHeart(Modifier.size(65.dp * fit)) }
    }
}

/** Draw the ribbon across the three people in a single continuous stroke. */
@Composable
fun PeopleScene(modifier: Modifier = Modifier) = Scene(340.dp, 143.dp, modifier, Alignment.BottomCenter) {
    Layer(R.drawable.art_people)
    val loop = rememberEntrance(140, tween(820, easing = SafetyMotion.Emphasised))
    val ribbon = remember {
        PathMeasure().apply {
            setPath(Path().apply {
                moveTo(6f, 109f)
                cubicTo(-7f, 121f, 7f, 146f, 74f, 127f)
                cubicTo(153f, 103f, 149f, 151f, 234f, 128f)
                cubicTo(285f, 114f, 329f, 152f, 337f, 111f)
            }, false)
        }
    }
    val part = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        scale(size.width / 340f, size.height / 143f, Offset.Zero) {
            part.reset()
            ribbon.getSegment(0f, ribbon.length * loop.value, part, true)
            drawPath(part, SafetyColor.Green, style = Stroke(5.8f, cap = StrokeCap.Round))
        }
    }
}

/** Family mode: the people who look out for you, with the mascot over them. */
@Composable
fun FamilyScene(modifier: Modifier = Modifier) = Scene(340.dp, 222.dp, modifier) { fit ->
    PeopleScene(Modifier.align(Alignment.BottomCenter).size(340.dp * fit, 143.dp * fit))
    Box(Modifier.align(Alignment.TopCenter).size(100.dp * fit), Alignment.Center) {
        StarBurst(Modifier.matchParentSize(), 420)
        PopIn(260, Modifier.width(74.dp * fit), from = {
            translationY = size.height * .6f * it
            rotationZ = -12f * it
            scaleX = 1f - .6f * it
            scaleY = scaleX
        }) { Mascot() }
    }
}

@Composable
fun HelpScene(modifier: Modifier = Modifier) = Scene(340.dp, 165.dp, modifier, Alignment.BottomCenter) {
    Layer(R.drawable.art_help)
    Pop(R.drawable.ill_help_heart, 190, .488f, .296f) {
        scaleX = 1 - .68f * it
        scaleY = scaleX
        rotationZ = -12f * it
        translationY = size.height * .13f * it
    }
}

/** An empty list: a message, an answer with a tick, and nothing to worry about. Drawn on a 152 x 96 grid, in the shapes of the message cards. */
@Composable
fun QuietScene(on: Color, modifier: Modifier = Modifier) = Canvas(modifier.size(133.dp, 84.dp)) {
    fun bubble(x: Float, y: Float, mine: Boolean, grow: Float = 0f) = Path().apply {
        fun round(r: Float) = CornerRadius(r + grow)
        addRoundRect(
            RoundRect(
                Rect(x - grow, y - grow, x + 88 + grow, y + 56 + grow), topLeft = round(20f), topRight = round(20f),
                bottomRight = round(if (mine) 6f else 20f), bottomLeft = round(if (mine) 20f else 6f),
            ),
        )
    }
    scale(size.width / 152, size.height / 96, Offset.Zero) {
        drawPath(bubble(0f, 4f, mine = false), Color(0xFFDDF1D0))
        for ((y, width) in listOf(22f to 50f, 36f to 32f)) drawRoundRect(Color.White, Offset(16f, y), Size(width, 7f), CornerRadius(3.5f))
        drawPath(bubble(60f, 38f, mine = true, grow = 5f), on)   // a gap in the colour of the card keeps the two apart
        drawPath(bubble(60f, 38f, mine = true), SafetyColor.Green)
        drawPath(Path().apply { moveTo(90f, 66f); lineTo(100f, 76f); lineTo(119f, 56f) }, SafetyColor.Forest, style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        for ((from, to) in listOf(Offset(112f, 25f) to Offset(108f, 15f), Offset(126f, 22f) to Offset(127f, 11f), Offset(140f, 26f) to Offset(146f, 17f))) {
            drawLine(SafetyColor.Yellow, from, to, 5f, StrokeCap.Round)
        }
    }
}
