package app.safetykeyboard.ui.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The line icons. One rule set for all of them, so they sit together as a family:
 *
 *  - a 24 grid with a live area of about 18, so round and square icons look the same size
 *  - a 2-unit round stroke, with solid silhouettes for active controls
 *  - symmetric icons are symmetric about x = 12, and lopsided ones are centred by eye
 */
object SafetyIcons {
    // Tabs
    val SparkShield by lazy {
        line("M13 4L12 3Q8 6 4 6V11Q4 18 12 22Q19 18 20 12", "M8 12L11 15L15 10",
            "M18 1Q18 6 13 6Q18 6 18 11Q18 6 23 6Q18 6 18 1Z")
    }
    val Home by lazy { line("M4 10.3L12 3.9L20 10.3V18.6A1.9 1.9 0 0 1 18.1 20.5H5.9A1.9 1.9 0 0 1 4 18.6Z", "M9.4 20.5V15.4A1 1 0 0 1 10.4 14.4H13.6A1 1 0 0 1 14.6 15.4V20.5") }
    val People by lazy { line(circle(9f, 7.8f, 3.6f), "M2.6 20.2A6.4 6.4 0 0 1 15.4 20.2", "M15.4 4.6A3.6 3.6 0 0 1 15.4 11", "M18.1 14.6A6.4 6.4 0 0 1 21.4 20.2") }
    private const val HEART = "M12 20.2C8 17.7 3.4 14 3.4 9.2C3.4 6.4 5.6 4.3 8.1 4.3C9.7 4.3 11.1 5.1 12 6.5C12.9 5.1 14.3 4.3 15.9 4.3C18.4 4.3 20.6 6.4 20.6 9.2C20.6 14 16 17.7 12 20.2Z"
    val Heart by lazy { line(HEART) }
    val Sliders by lazy { line("M3 7.8H12.8", "M18.4 7.8H21", circle(15.6f, 7.8f, 2.8f), "M3 16.2H5.6", "M11.2 16.2H21", circle(8.4f, 16.2f, 2.8f)) }

    // Optical counterparts of the outlines. The door and gaps stay open at 24 dp.
    val HomeFilled by lazy { solid("M3 10.7Q3 9.7 4 8.9L10.5 3.6Q12 2.4 13.5 3.6L20 8.9Q21 9.7 21 10.7V18.5Q21 21.5 18 21.5H14V16Q14 14.9 12.9 14.9H11.1Q10 14.9 10 16V21.5H6Q3 21.5 3 18.5Z") }
    val PeopleFilled by lazy {
        solid(circle(9f, 7.7f, 4.4f) + "M1.6 19.5C1.6 15.9 4.9 13.5 9 13.5S16.4 15.9 16.4 19.5Q16.4 21 14.9 21H3.1Q1.6 21 1.6 19.5Z" +
            "M14 3.9C20.9 2.2 20.9 13.1 14 11.4C15.8 9.2 15.8 6.1 14 3.9ZM15.5 13.5C19.4 13.5 22.4 16.2 22.4 19.5Q22.4 21 20.9 21H18.3C18.9 18.1 17.9 15.5 15.5 13.5Z")
    }
    val HeartFilled by lazy { line(HEART, fill = true) }
    val SlidersFilled by lazy {
        line("M3 7.8H12.8", "M18.4 7.8H21", circle(15.6f, 7.8f, 3.2f), "M3 16.2H5.6", "M11.2 16.2H21", circle(8.4f, 16.2f, 3.2f), fill = true)
    }

    private fun solid(path: String): ImageVector = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).apply { addPath(addPathNodes(path), fill = SolidColor(Color.Black)) }.build()

    // Risks
    val Key by lazy { line(circle(7.9f, 16.1f, 4.1f), "M10.9 13.1L20 4", "M16.6 7.4L19.4 10.2", "M13.6 10.4L15.6 12.4") }
    val Parcel by lazy { line("M12 3.2L19.7 7.6V16.4L12 20.8L4.3 16.4V7.6Z", "M4.6 7.8L12 12L19.4 7.8", "M12 12V20.5") }
    val Clock by lazy { line(circle(12f, 12f, 8.6f), "M12 7.2V12L15.2 14.2") }
    val Lock by lazy { line("M7.4 10.6H16.6A2.4 2.4 0 0 1 19 13V18.1A2.4 2.4 0 0 1 16.6 20.5H7.4A2.4 2.4 0 0 1 5 18.1V13A2.4 2.4 0 0 1 7.4 10.6Z", "M8 10.6V7.5A4 4 0 0 1 16 7.5V10.6") }
    val ChatMinus by lazy { line(BUBBLE, "M8.8 10.2H15.2") }
    val Chat by lazy { line(BUBBLE) }

    // Actions
    val Back by lazy { line("M20 12H4.4", "M11 5.4L4.4 12L11 18.6") }
    val Chevron by lazy { line("M9.4 5.6L15.8 12L9.4 18.4") }
    val Plus by lazy { line("M12 5V19", "M5 12H19") }
    val Check by lazy { line("M4.9 12L9.7 16.8L19.1 7.2") }
    val Close by lazy { line("M6.5 6.5L17.5 17.5", "M17.5 6.5L6.5 17.5") }
    val Send by lazy { line("M12 19.6V5", "M5.4 11.4L12 4.8L18.6 11.4") }
    val Trash by lazy { line("M4.4 6.6H19.6", "M9 6.6V5.2A1.7 1.7 0 0 1 10.7 3.5H13.3A1.7 1.7 0 0 1 15 5.2V6.6", "M6.4 6.6L7.1 18.6A2 2 0 0 0 9.1 20.5H14.9A2 2 0 0 0 16.9 18.6L17.6 6.6") }
    val Pencil by lazy { line("M4.4 19.6L5.2 15.6L15.9 4.9A2.25 2.25 0 0 1 19.1 8.1L8.4 18.8Z", "M13.8 7L17 10.2") }
    val Download by lazy { line("M12 4V15", "M6.8 10.2L12 15.4L17.2 10.2", "M4.4 20H19.6") }
    val Pause by lazy { line("M8.6 5.6V18.4", "M15.4 5.6V18.4") }
    val Refresh by lazy { line("M19.6 5V10H14.6", "M19.3 10A8 8 0 1 0 19.7 14.4") }
    val Swap by lazy { line("M4 8H19", "M15.2 4.2L19 8L15.2 11.8", "M20 16H5", "M8.8 12.2L5 16L8.8 19.8") }

    // Things
    val ShieldCheck by lazy { line(SHIELD, "M8.7 11.6L11 13.9L15.3 9.6") }
    val Bell by lazy { line("M6 9.8A6 6 0 0 1 18 9.8C18 13.4 19 15.2 20 16.6H4C5 15.2 6 13.4 6 9.8Z", "M9.9 20A2.6 2.6 0 0 0 14.1 20") }
    val Phone by lazy { line("M6.3 3.6H8.6A1.2 1.2 0 0 1 9.75 4.45L10.75 7.6A1.2 1.2 0 0 1 10.4 8.85L8.9 10.1A12.2 12.2 0 0 0 13.9 15.1L15.15 13.6A1.2 1.2 0 0 1 16.4 13.25L19.55 14.25A1.2 1.2 0 0 1 20.4 15.4V17.7A2.7 2.7 0 0 1 17.5 20.4A15.3 15.3 0 0 1 3.6 6.5A2.7 2.7 0 0 1 6.3 3.6Z") }
    val DeviceCheck by lazy { line("M8.9 2.9H15.1A2.3 2.3 0 0 1 17.4 5.2V18.8A2.3 2.3 0 0 1 15.1 21.1H8.9A2.3 2.3 0 0 1 6.6 18.8V5.2A2.3 2.3 0 0 1 8.9 2.9Z", "M9.5 11.9L11.3 13.7L14.5 10.3") }
    val CloudOff by lazy { line("M4 4L20 20", "M7.6 7.9A4.9 4.9 0 0 0 6.2 9.1A4.7 4.7 0 0 0 7.2 18.4H16.4", "M10.4 6.1A5.4 5.4 0 0 1 16.9 10.4H17.3A4 4 0 0 1 20.2 17.1") }
    val Bookmark by lazy { line("M8 3.8H16A1.8 1.8 0 0 1 17.8 5.6V20.2L12 15.8L6.2 20.2V5.6A1.8 1.8 0 0 1 8 3.8Z") }
    val Person by lazy { line(circle(12f, 7.8f, 3.9f), "M4.8 20.2A7.2 7.2 0 0 1 19.2 20.2") }
    val Keyboard by lazy { line("M5.2 5.8H18.8A2.2 2.2 0 0 1 21 8V16A2.2 2.2 0 0 1 18.8 18.2H5.2A2.2 2.2 0 0 1 3 16V8A2.2 2.2 0 0 1 5.2 5.8Z", "M7 10H7.02", "M12 10H12.02", "M17 10H17.02", "M8.6 14.2H15.4") }

    // Keys
    val Smile by lazy { line(circle(12f, 12f, 8.6f), "M9 9.8H9.02", "M15 9.8H15.02", "M8.4 14A4.3 4.3 0 0 0 15.6 14") }
    val Shift by lazy { line(SHIFT) }
    val ShiftOn by lazy { line(SHIFT, fill = true) }
    val CapsLock by lazy { line("M12 3.2L19.2 10.6H15.4V16.4H8.6V10.6H4.8Z", "M8.6 20.4H15.4", fill = true) }
    val Backspace by lazy { line("M9.3 5.2H18.8A2.2 2.2 0 0 1 21 7.4V16.6A2.2 2.2 0 0 1 18.8 18.8H9.3L3 12Z", "M12.1 9.6L16.9 14.4", "M16.9 9.6L12.1 14.4") }

    // A square corner bottom left makes the tail, as on the message cards.
    private const val BUBBLE = "M6.6 4.2H17.4A2.6 2.6 0 0 1 20 6.8V13.6A2.6 2.6 0 0 1 17.4 16.2H9.4L4 20.4V6.8A2.6 2.6 0 0 1 6.6 4.2Z"
    private const val SHIFT = "M12 4L19.4 11.6H15.4V19.6H8.6V11.6H4.6Z"
    private const val SHIELD = "M12 2.9C14 4.7 16.6 5.7 19.6 5.9V11.4C19.6 15.9 16.8 19.4 12 21.4C7.2 19.4 4.4 15.9 4.4 11.4V5.9C7.4 5.7 10 4.7 12 2.9Z"

    private fun circle(x: Float, y: Float, r: Float) = "M${x - r} ${y}A$r $r 0 1 1 ${x + r} ${y}A$r $r 0 1 1 ${x - r} ${y}Z"

    /** The colour is a placeholder: Icon() tints it. */
    private fun line(vararg paths: String, fill: Boolean = false): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
            for (p in paths) {
                addPath(
                    addPathNodes(p),
                    fill = if (fill) SolidColor(Color.Black) else null,
                    stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
