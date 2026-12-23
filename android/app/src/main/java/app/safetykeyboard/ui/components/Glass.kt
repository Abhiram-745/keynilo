package app.safetykeyboard.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.theme.SafetyColor

/** A live recording of whatever scrolls underneath the glass. */
class Backdrop(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal var frame by mutableIntStateOf(0)
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** Put this on the screen behind the glass. */
fun Modifier.backdropSource(backdrop: Backdrop, page: Color): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .graphicsLayer()   // its own layer, so redrawing the glass does not redraw the screen
    .drawWithContent {
        backdrop.layer.record {
            drawRect(page)
            this@drawWithContent.drawContent()
        }
        drawLayer(backdrop.layer)
        // Without reading it: a draw that reads what it writes would ask to be drawn again for ever.
        backdrop.frame = Snapshot.withoutReadObservation { backdrop.frame } + 1
    }

/**
 * Liquid glass, in the order of the handoff sheet, back to front:
 *
 *  1. Colour: saturation 1.8, darkened to 65%
 *  2. Frost in the middle: blur 11, so the words behind it cannot be read
 *  3. Bend at the rim: the outer 15 bends light by up to 23, with a blur of 1.2 so that the bend stays visible
 *  4. Tint: #102E00 at 68%, which keeps white labels at 7.9:1 over a white screen
 *  5. Bright rim: 92% along the top, 24% at the sides, 40% below
 *
 * The bend needs AGSL (Android 13). Android 12 gets everything else. Android 10 and 11 cannot blur, so there the bar is
 * nearly solid, because half-readable text behind it would be worse than no glass at all.
 */
fun Modifier.liquidGlass(backdrop: Backdrop): Modifier = composed {
    val frost = rememberGraphicsLayer()
    val rim = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val lens = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Lens() else null }

    onGloballyPositioned { origin = it.positionInRoot() }.drawWithCache {
        val pill = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(size.height / 2))) }
        val hairline = 1.dp.toPx()
        val rimLight = Brush.verticalGradient(
            0f to Color.White.copy(alpha = .92f), .35f to Color.White.copy(alpha = .24f), 1f to Color.White.copy(alpha = .40f),
        )
        if (canBlur) {
            frost.colorFilter = glassColour
            frost.renderEffect = BlurEffect(11.dp.toPx(), 11.dp.toPx(), TileMode.Clamp)
            if (lens != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                rim.colorFilter = glassColour
                rim.renderEffect = lens.effect(size, rim = 15.dp.toPx(), bend = 23.dp.toPx(), blur = 1.2.dp.toPx())
            }
        }
        onDrawBehind {
            backdrop.frame   // read it, so the glass redraws whenever the screen behind it does
            clipPath(pill) {
                if (canBlur) {
                    val shift = backdrop.origin - origin
                    fun GraphicsLayer.copyBackdrop() = record { translate(shift.x, shift.y) { drawLayer(backdrop.layer) } }
                    frost.copyBackdrop()
                    drawLayer(frost)
                    if (lens != null) {
                        rim.copyBackdrop()
                        drawLayer(rim)
                    }
                }
                drawRect(SafetyColor.GlassTint.copy(alpha = if (canBlur) .68f else .96f))
            }
            drawRim(rimLight, hairline)
        }
    }
}

/** A hairline that sits just inside the edge, so it stays the same width all the way round. */
internal fun DrawScope.drawRim(light: Brush, width: Float) {
    drawRoundRect(
        light, topLeft = Offset(width / 2, width / 2), size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius((size.height - width) / 2), style = Stroke(width),
    )
}

/**
 * Saturation 1.8, then darkened to about 65%. The design files render this in a browser, which works in another order
 * and comes out greener. These three amounts give the same colour as the design: #3C572B over a white screen.
 */
private val glassColour = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(1.8f)
        listOf(.60f, .686f, .527f).forEachIndexed { row, light -> for (column in 0..2) this[row, column] = this[row, column] * light }
    },
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Lens {
    private val shader = RuntimeShader(AGSL)

    fun effect(size: Size, rim: Float, bend: Float, blur: Float) = shader.run {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("rim", rim)
        setFloatUniform("bend", bend)
        val lens = RenderEffect.createRuntimeShaderEffect(this, "content")
        RenderEffect.createChainEffect(lens, RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)).asComposeRenderEffect()
    }

    private companion object {
        // Distance to the edge of a pill is distance to its spine. Close to the edge, light comes from further
        // inside, following the curve of a quarter circle. Further in, this layer fades out and the frost shows.
        const val AGSL = """
            uniform shader content;
            uniform float2 size;
            uniform float rim;
            uniform float bend;

            half4 main(float2 p) {
                float2 middle = size * 0.5;
                float radius = middle.y;
                float2 fromMiddle = p - middle;
                float spine = clamp(fromMiddle.x, radius - middle.x, middle.x - radius);
                float2 away = fromMiddle - float2(spine, 0.0);
                float distance = length(away);
                float inside = radius - distance;
                if (inside > rim) return half4(0.0);

                float t = clamp(1.0 - inside / rim, 0.0, 1.0);
                float pull = bend * (1.0 - sqrt(1.0 - t * t));
                float2 outward = away / max(distance, 0.001);
                half4 colour = content.eval(p - outward * pull);
                return colour * half(smoothstep(0.0, 0.45, t));
            }
        """
    }
}
