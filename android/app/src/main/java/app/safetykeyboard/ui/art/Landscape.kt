package app.safetykeyboard.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.safetykeyboard.R
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.rememberEntrance

/** Takes the colour out of a picture: 1 leaves it as it is, and 0 leaves only greys. */
internal fun Modifier.drained(colour: () -> Float) = drawWithContent {
    val left = colour()
    if (left >= 1f) return@drawWithContent drawContent()
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(left) }) }
    drawIntoCanvas {
        // A little wider than the picture, because the rays of the sun may reach past its edge.
        it.saveLayer(size.toRect().inflate(size.minDimension / 4), paint)
        drawContent()
        it.restore()
    }
}

/** Dry land at the edge of the lake, for a blanket to lie on. */
@Composable
internal fun Hill(modifier: Modifier) = Canvas(modifier) {
    val top = size.height - 62.dp.toPx()
    drawOval(Color(0xFF122B22), Offset(-size.width * .25f, top), Size(size.width * 1.5f, 220.dp.toPx()))
}

/** Keep the horizon low. Extend the sky to fit taller text and the wide layouts on tablets. */
@Composable
internal fun ProtectionLandscape(modifier: Modifier = Modifier, alive: Boolean = true, press: () -> Float = { 0f }) {
    val dark = LocalPalette.current.dark
    val sky = if (dark) Color(0xFF0C1B41) else Color(0xFFDFF8D1)
    val appear = rememberEntrance(0, SafetyMotion.slide())
    BoxWithConstraints(modifier.background(sky), contentAlignment = Alignment.BottomEnd) {
        val width = minOf(maxWidth, maxHeight * 2.25f)
        val height = minOf(maxHeight, maxWidth * .5f)
        val extendTop = maxHeight > height
        val haze = remember(sky) {
            Brush.horizontalGradient(0f to sky, .25f to sky.copy(.63f), .48f to sky.copy(.46f), .73f to sky.copy(0f))
        }
        val top = remember(sky) {
            Brush.verticalGradient(0f to sky, .24f to sky.copy(0f))
        }
        Alive(
            if (dark) R.drawable.art_lake else R.drawable.art_meadow,
            Modifier.size(width, height).drawWithContent {
                drawContent()
                drawRect(haze)
                if (extendTop) drawRect(top)
            }.graphicsLayer {
                scaleX = 1f + .09f * (1f - appear.value).coerceAtLeast(0f) + .04f * press()
                scaleY = scaleX
            }, alive, ContentScale.FillBounds,
        )
    }
}
