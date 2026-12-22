package app.safetykeyboard.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.safetykeyboard.R

// Colour, space, corners and type from design/claude-design/SafetyDesign.kt and the handoff sheet.

object SafetyColor {
    val Mint = Color(0xFFF2F5EE)
    val Line = Color(0xFFE3E8DE)
    val Green = Color(0xFF9FE870)
    val GreenPressed = Color(0xFF8FDC61)
    val Forest = Color(0xFF163300)
    val White = Color(0xFFFFFFFF)
    val Ink = Color(0xFF0E130A)          // row titles, message text
    val Grey = Color(0xFF454745)         // supporting text, 9.4:1 on white
    val YellowSoft = Color(0xFFFFF0A8)   // risk chip, alert icon
    val Yellow = Color(0xFFFFE15C)       // highlight in a message
    val Edge = Color(0xFF7B8573)         // field outlines, idle page dots
    val SwitchOff = Color(0xFF76806F)
    val KeyFunction = Color(0xFFCFD7C7)
    val KeyPressed = Color(0xFFBCC7B2)
    val GlassTint = Color(0xFF102E00)    // drawn at 68%
    val Scrim = Color(0x8C0B1A00)
}

object SafetySpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val screen = 24.dp
    val section = 32.dp

    /** The floating tab bar, plus air above it, so the last row can always scroll clear. */
    val tabBarClearance = 68.dp + 8.dp + 24.dp
}

object SafetyShape {
    val Key = RoundedCornerShape(8.dp)
    val Field = RoundedCornerShape(16.dp)
    val Avatar = RoundedCornerShape(22.dp)
    val Card = RoundedCornerShape(24.dp)
    val Hero = RoundedCornerShape(28.dp)
    val Sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val Message = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 8.dp)
    val Pill = CircleShape
}

// Bricolage Grotesque has an optical size axis. The extra-bold cut is drawn for headlines (36) and the
// bold cut for section titles (24), which is what a browser picks by itself in the design files.
private val DisplayFamily = FontFamily(
    Font(R.font.bricolage_grotesque_bold, FontWeight.Bold),
    Font(R.font.bricolage_grotesque_extrabold, FontWeight.ExtraBold),
)
private val TextFamily = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
)

// Line boxes work as they do in the design files: text sits in the middle of its line height, and
// nothing is trimmed from the first or last line.
private val CenteredLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun display(size: Float, line: Float, weight: FontWeight = FontWeight.ExtraBold) = TextStyle(
    fontFamily = DisplayFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = (-0.02).em, color = SafetyColor.Forest,
    lineHeightStyle = CenteredLine, platformStyle = NoFontPadding,
)

private fun text(size: Float, line: Float, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = TextFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = if (size >= 18f) (-0.01).em else 0.em, color = SafetyColor.Ink,
    lineHeightStyle = CenteredLine, platformStyle = NoFontPadding,
)

/**
 * The type scale, with the "Larger text" column of the handoff sheet when [larger] is on.
 *
 * It also follows Android's own font size. Reading text grows all the way with it. Headlines are
 * already big, so they stop at [DISPLAY_LIMIT] and never push the message off the screen.
 */
fun safetyTypography(larger: Boolean, fontScale: Float = 1f): Typography {
    val d = if (fontScale > DISPLAY_LIMIT) DISPLAY_LIMIT / fontScale else 1f
    fun size(normal: Int, large: Int) = (if (larger) large else normal).toFloat()
    fun big(n: Int, nl: Int, l: Int, ll: Int, w: FontWeight = FontWeight.ExtraBold) = display(size(n, l) * d, size(nl, ll) * d, w)
    return Typography(
        displayLarge = big(56, 52, 64, 60),                                    // Welcome
        displayMedium = big(46, 48, 53, 55),                                   // Take a moment, big numbers
        headlineLarge = big(38, 40, 44, 46),                                   // screen titles
        headlineMedium = big(32, 36, 37, 41),                                  // protection card, privacy, sheets
        titleLarge = big(24, 28, 28, 32, FontWeight.Bold),                     // sections, warnings
        titleMedium = text(size(18, 23), size(24, 31), FontWeight.SemiBold).copy(lineBreak = LineBreak.Heading),   // rows, buttons
        titleSmall = text(size(16, 21), size(22, 29), FontWeight.SemiBold),    // chips, small buttons
        bodyLarge = text(size(18, 23), size(26, 34)),                          // all reading text
        bodyMedium = text(size(18, 23), size(28, 36)),                         // a quoted message, with room for the marker
        bodySmall = text(size(16, 21), size(22, 29)),                          // supporting text
        labelMedium = text(size(14, 16), size(18, 20), FontWeight.Medium),     // tab bar and chart labels only
    )
}

private const val DISPLAY_LIMIT = 1.3f
