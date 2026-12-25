package app.safetykeyboard.ui.art

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.imageResource
import app.safetykeyboard.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay

// Trees and clouds sway in the landscapes. Each picture stays one flat image that is bent around a few pins (Cast.kt).

/** Seconds that only pass while [running]. About 30 pictures a second is enough for this, and it spares the battery. */
@Composable
internal fun rememberSeconds(running: Boolean): FloatState {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val before = seconds.floatValue
        var start = -1L
        while (true) {
            withInfiniteAnimationFrameMillis {
                if (start < 0) start = it
                seconds.floatValue = before + (it - start) / 1000f
            }
            delay(24)
        }
    }
    return seconds
}

/** A painted picture that moves while somebody can see it. It starts from the pose it was painted in, and with reduced motion it stays there. */
@Composable
fun Alive(@DrawableRes id: Int, modifier: Modifier = Modifier, active: Boolean = true, contentScale: ContentScale = ContentScale.Fit) {
    val image = ImageBitmap.imageResource(id)
    val part = cast[id]
    var seen by remember { mutableStateOf(false) }
    val seconds = rememberSeconds(active && seen && part != null && !LocalReducedMotion.current)
    val painter = remember(image, part) { AlivePainter(image, part ?: Part(), seconds) }
    // Not an Image, because that would cut off a head which leans out of its picture.
    Box(modifier.onGloballyPositioned { seen = !it.boundsInWindow().isEmpty }.graphicsLayer().paint(painter, contentScale = contentScale))
}

/** An object that hangs in the air: it turns and rises a little, each at its own pace. */
fun Modifier.adrift(turn: Float, every: Float, rise: Float = .025f): Modifier = composed {
    val seconds = rememberSeconds(!LocalReducedMotion.current)
    graphicsLayer {
        val t = seconds.floatValue
        rotationZ = turn * sway(t / every) * settle(t)
        translationY = size.height * rise * sin(t / every * 2 * PI.toFloat() * .8f) * settle(t)
    }
}

/** Movement grows from nothing, so that a picture never jumps when it wakes up. */
private fun settle(seconds: Float) = (seconds / 1.6f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** To and fro without an end, and never quite the same twice. */
private fun sway(x: Float) = (x * 2 * PI.toFloat()).let { sin(it) * .72f + sin(it * 3.7f + 1) * .28f }

/**
 * Whatever lies within half of [reachX] and [reachY] of the middle moves as one, and beyond that less and less.
 * It turns by [turn] degrees around [x], [y], or without a turn it shifts by [x], [y]. One round takes [every] seconds.
 */
internal class Pin(
    val midX: Float, val midY: Float, val reachX: Float, val reachY: Float,
    val x: Float, val y: Float, val turn: Float = 0f, val every: Float,
)

/** A picture that [fills] its frame has no empty edges. [extra] is drawn on top, and gets the seconds. */
internal class Part(val pins: List<Pin> = emptyList(), val fills: Boolean = false, val extra: (DrawScope.(Float) -> Unit)? = null)

private class AlivePainter(private val image: ImageBitmap, private val part: Part, private val seconds: FloatState) : Painter() {
    override val intrinsicSize = Size(image.width.toFloat(), image.height.toFloat())
    private val bitmap = image.asAndroidBitmap().also { it.setHasMipMap(true) }
    private val moves = FloatArray(4 * PINS)
    private val bent by lazy { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Bent(bitmap, part) else null }
    private val mesh by lazy { Mesh(bitmap, part) }

    override fun DrawScope.onDraw() {
        val t = seconds.floatValue
        scale(size.width / image.width, size.height / image.height, Offset.Zero) {
            if (t == 0f || part.pins.isEmpty()) drawImage(image)
            else {
                val much = settle(t)
                part.pins.forEachIndexed { i, pin ->
                    val k = sway(t / pin.every + i * .37f) * much
                    moves[4 * i] = if (pin.turn == 0f) pin.x * k else pin.x
                    moves[4 * i + 1] = if (pin.turn == 0f) pin.y * k else pin.y
                    moves[4 * i + 2] = pin.turn * k * PI.toFloat() / 180
                    moves[4 * i + 3] = if (pin.turn == 0f) 0f else 1f
                }
                val canvas = drawContext.canvas.nativeCanvas
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) bent?.draw(canvas, moves) else mesh.draw(canvas, moves)
            }
            part.extra?.invoke(this, t)
        }
    }
}

/** Android 13 and later: a shader looks up where every point came from. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Bent(bitmap: Bitmap, private val part: Part) {
    private val w = bitmap.width.toFloat()
    private val h = bitmap.height.toFloat()
    private val pad = if (part.fills) 0f else w * .05f   // room to lean out of the picture
    private val shader = RuntimeShader(AGSL)
    private val paint = Paint().also { it.shader = shader }

    init {
        val edge = if (part.fills) Shader.TileMode.CLAMP else Shader.TileMode.DECAL
        shader.setInputShader("art", BitmapShader(bitmap, edge, edge).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        shader.setFloatUniform("zone", FloatArray(4 * PINS) { i -> part.pins.getOrNull(i / 4)?.let { listOf(it.midX, it.midY, it.reachX, it.reachY)[i % 4] } ?: 0f })
    }

    fun draw(canvas: android.graphics.Canvas, moves: FloatArray) {
        shader.setFloatUniform("move", moves)
        canvas.drawRect(-pad, -pad, w + pad, h + pad, paint)
    }
}

/** Android 10 to 12: the same movement on a grid. */
private class Mesh(private val bitmap: Bitmap, private val part: Part) {
    private val points = FloatArray(2 * (GRID + 1) * (GRID + 1))
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun draw(canvas: android.graphics.Canvas, moves: FloatArray) {
        for (i in 0 until points.size / 2) {
            val x = i % (GRID + 1) * bitmap.width / GRID.toFloat()
            val y = i / (GRID + 1) * bitmap.height / GRID.toFloat()
            var toX = x
            var toY = y
            part.pins.forEachIndexed { n, pin ->
                val far = ((hypot((x - pin.midX) / pin.reachX, (y - pin.midY) / pin.reachY) - .5f) * 2).coerceIn(0f, 1f)
                val much = 1 - far * far * (3 - 2 * far)
                val a = moves[4 * n]
                val b = moves[4 * n + 1]
                val s = sin(moves[4 * n + 2])
                val c = cos(moves[4 * n + 2])
                toX += much * if (pin.turn == 0f) a else c * (x - a) - s * (y - b) - (x - a)
                toY += much * if (pin.turn == 0f) b else s * (x - a) + c * (y - b) - (y - b)
            }
            points[2 * i] = toX
            points[2 * i + 1] = toY
        }
        canvas.drawBitmapMesh(bitmap, GRID, GRID, points, 0, null, 0, paint)
    }
}

private const val GRID = 32
private const val PINS = 6

private const val AGSL = """
    uniform shader art;
    uniform float4 zone[6];
    uniform float4 move[6];   // a pivot, an angle and 1, or a shift and two zeros

    half4 main(float2 p) {
        float2 q = p;
        for (int i = 0; i < 6; i++) {
            if (zone[i].z > 0.0) {
                float w = 1.0 - smoothstep(0.5, 1.0, length((p - zone[i].xy) / zone[i].zw));
                float2 d = p - move[i].xy;
                float s = sin(move[i].z);
                float c = cos(move[i].z);
                q -= w * (move[i].w > 0.0 ? d - float2(c * d.x + s * d.y, c * d.y - s * d.x) : move[i].xy);
            }
        }
        return art.eval(q);
    }
"""
