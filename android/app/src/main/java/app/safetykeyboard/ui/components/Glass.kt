package app.safetykeyboard.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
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
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.theme.SafetyColor
import kotlin.math.roundToInt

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
 * Frosted glass after the iOS 26 tab bar, back to front:
 *
 *  1. The page behind it, a little more colourful, with a blur of 24
 *  2. The fill: white by day and #1C1C1E by night, at 82%
 *  3. A hairline just inside the edge: white at 12%
 *
 * Android 10 and 11 cannot blur. There the fill lets very little through, because half-readable words behind the tabs
 * would be worse than no glass at all.
 */
fun Modifier.frostedGlass(backdrop: Backdrop): Modifier = composed {
    val frost = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val fill = SafetyColor.Glass

    onGloballyPositioned { origin = it.positionInRoot() }.drawWithCache {
        val pill = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(size.height / 2))) }
        val hairline = 1.dp.toPx()
        // What lies just outside the glass shines in as well, so a row comes in slowly instead of jumping in at the edge.
        val beyond = 48.dp.roundToPx()
        val wide = IntSize(size.width.roundToInt() + 2 * beyond, size.height.roundToInt() + 2 * beyond)
        if (CAN_BLUR) {
            frost.colorFilter = vivid
            frost.renderEffect = BlurEffect(24.dp.toPx(), 24.dp.toPx(), TileMode.Clamp)
        }
        onDrawBehind {
            backdrop.frame   // read it, so the glass redraws whenever the screen behind it does
            clipPath(pill) {
                if (CAN_BLUR) {
                    val shift = backdrop.origin - origin + Offset(beyond.toFloat(), beyond.toFloat())
                    frost.record(wide) { translate(shift.x, shift.y) { drawLayer(backdrop.layer) } }
                    translate(-beyond.toFloat(), -beyond.toFloat()) { drawLayer(frost) }
                }
                drawRect(fill.copy(alpha = if (CAN_BLUR) .82f else .97f))
            }
            drawRim(SolidColor(Color.White.copy(alpha = .12f)), hairline)
        }
    }
}

private val CAN_BLUR = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Blurring turns colours to mud. This gives some of it back, as Apple's glass does. */
private val vivid = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.6f) })

/** A hairline that sits just inside the edge, so it stays the same width all the way round. */
internal fun DrawScope.drawRim(light: Brush, width: Float, size: Size = this.size) {
    drawRoundRect(
        light, topLeft = Offset(width / 2, width / 2), size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius((size.height - width) / 2), style = Stroke(width),
    )
}

/** The edge of a drop of glass, which bends whatever lies under it. Needs AGSL, which came with Android 13. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Lens {
    private val shader = RuntimeShader(AGSL)

    /**
     * Light within [rim] of the round ends of a pill of this [size] comes from up to [bend] further inside. The pill
     * starts [edge] pixels in from the left and top of what is drawn.
     */
    fun effect(size: Size, rim: Float, bend: Float, edge: Float = 0f) = shader.run {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("edge", edge)
        setFloatUniform("rim", rim)
        setFloatUniform("bend", bend)
        RenderEffect.createRuntimeShaderEffect(this, "content").asComposeRenderEffect()
    }

    private companion object {
        // Distance to the edge of a pill is distance to its spine. Close to the edge, light comes from further inside,
        // following the curve of a quarter circle. Only at the two ends: a word that lies along the long sides must stay a word.
        const val AGSL = """
            uniform shader content;
            uniform float2 size;
            uniform float rim;
            uniform float bend;
            uniform float edge;

            half4 main(float2 p) {
                float2 middle = size * 0.5;
                float radius = middle.y;
                float2 fromMiddle = p - edge - middle;
                float spine = clamp(fromMiddle.x, min(radius - middle.x, 0.0), max(middle.x - radius, 0.0));
                float2 away = fromMiddle - float2(spine, 0.0);
                float distance = length(away);
                float t = clamp(1.0 - (radius - distance) / rim, 0.0, 1.0);
                float2 outward = away / max(distance, 0.001);
                float pull = bend * (1.0 - sqrt(1.0 - t * t)) * outward.x * outward.x;
                return content.eval(p - outward * pull);
            }
        """
    }
}
