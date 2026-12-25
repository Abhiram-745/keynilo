package app.safetykeyboard.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import app.safetykeyboard.R
import kotlin.math.sin

// What moves in a painted landscape. All places are in the picture's own pixels: a new or resized file needs new ones here.
// People are never bent: those who move are drawn in parts, see Acting.kt.

internal val cast: Map<Int, Part> = mapOf(
    R.drawable.art_train to Part { t ->
        // Lights go by in the dark outside.
        clipPath(window) {
            for (i in 0..4) {
                val x = 700f - (t * (120f + 38 * i) + i * 170) % 460
                val y = 120f + i * 47 + 22 * sin(i * 2.4f)
                drawLine(Color(0xFFFFD98A), Offset(x, y - (600 - x) * .06f), Offset(x + 14 + 5 * i, y - (600 - x) * .06f - 1), 5f + i, StrokeCap.Round, alpha = .55f)
            }
        }
    },
    R.drawable.art_meadow to Part(fills = true, pins = listOf(
        Pin(1090f, 200f, 330f, 170f, 16f, 0f, every = 17f), Pin(1085f, 545f, 170f, 150f, 1085f, 660f, 4f, 4.2f), Pin(1096f, 385f, 42f, 110f, 1096f, 450f, 2.5f, 5f),
        Pin(430f, 560f, 330f, 70f, 7f, 0f, every = 5f),
    )),
    R.drawable.art_lake to Part(fills = true, pins = listOf(
        Pin(900f, 70f, 210f, 200f, 14f, 8f, every = 9f), Pin(880f, 215f, 300f, 130f, -16f, 7f, every = 11f), Pin(1130f, 420f, 75f, 170f, 1130f, 560f, 1.6f, 6f),
    )),
)

/** The glass of the train's window, right of his hand. */
private val window = Path().apply {
    moveTo(350f, 60f); lineTo(585f, 25f); lineTo(596f, 40f); lineTo(596f, 385f); lineTo(350f, 345f); close()
}
