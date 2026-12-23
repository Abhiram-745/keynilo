package app.safetykeyboard.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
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

/** The colours that change between light and dark. The light ones are from the design. */
@Immutable
class Palette(
    val dark: Boolean,
    val page: Color, val card: Color, val line: Color, val pop: Color,
    val title: Color, val ink: Color, val grey: Color,
    val accent: Color, val onAccent: Color, val hero: Color, val bar: Color,
    val warn: Color, val mark: Color, val edge: Color, val switchOff: Color,
    val keyBoard: Color, val key: Color, val keyFunction: Color, val keyPressed: Color,
    val glass: Color, val tabIdle: Color,
)

val LightPalette = Palette(
    dark = false,
    page = Color(0xFFFFFFFF), card = Color(0xFFF2F5EE), line = Color(0xFFE3E8DE), pop = Color(0xFFFFFFFF),
    title = Color(0xFF163300), ink = Color(0xFF0E130A), grey = Color(0xFF454745),
    accent = Color(0xFF163300), onAccent = Color(0xFF9FE870), hero = Color(0xFF163300), bar = Color(0xFF9FE870),
    warn = Color(0xFFFFF0A8), mark = Color(0xFFFFE15C), edge = Color(0xFF7B8573), switchOff = Color(0xFF76806F),
    keyBoard = Color(0xFFE3E8DE), key = Color(0xFFFFFFFF), keyFunction = Color(0xFFCFD7C7), keyPressed = Color(0xFFBCC7B2),
    glass = Color(0xFFFFFFFF), tabIdle = Color(0xFF6C6C70),
)

/** The same greens after dark. Every text colour keeps at least 7:1 on the surfaces it is used on. */
val DarkPalette = Palette(
    dark = true,
    page = Color(0xFF10160C), card = Color(0xFF20291A), line = Color(0xFF313C2A), pop = Color(0xFF2A3523),
    title = Color(0xFFDDF6CB), ink = Color(0xFFF0F4EB), grey = Color(0xFFC2CABB),
    accent = Color(0xFF9FE870), onAccent = Color(0xFF163300), hero = Color(0xFF1C3F04), bar = Color(0xFF557A3C),
    warn = Color(0xFF3C360F), mark = Color(0xFF665800), edge = Color(0xFF8A9581), switchOff = Color(0xFF6F7968),
    keyBoard = Color(0xFF171F12), key = Color(0xFF3B4732), keyFunction = Color(0xFF28321F), keyPressed = Color(0xFF52614A),
    glass = Color(0xFF1C1C1E), tabIdle = Color(0xFFAEAEB2),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

object SafetyColor {
    // The same in light and dark.
    val Green = Color(0xFF9FE870)
    val GreenPressed = Color(0xFF8FDC61)
    val Forest = Color(0xFF163300)       // drawn on green and yellow
    val White = Color(0xFFFFFFFF)        // drawn on Hero
    val OnBright = Color(0xFF0E130A)     // reading text on green
    val Yellow = Color(0xFFFFE15C)
    val Blue = Color(0xFF007AFF)         // the open tab, and nothing else
    val BlueDay = Color(0xFF0040DD)
    val BlueNight = Color(0xFF409CFF)
    val SwitchOn = Color(0xFF34C759)
    val Scrim = Color(0x8C0B1A00)

    /** Behind everything. */
    val Page: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.page
    val Card: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.card
    val Line: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.line

    /** The warning card above the keys. */
    val Pop: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.pop

    /** Headlines and icons. */
    val Title: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.title

    /** Row titles and message text. */
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ink

    /** Supporting text. */
    val Grey: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.grey

    /** Whatever has to stand out: progress, today, the next step. */
    val Accent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onAccent

    /** The deep green cards. */
    val Hero: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.hero
    val Bar: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.bar

    /** The risk chip and the alert icon. */
    val Warn: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.warn

    /** The marker over risky words. */
    val Mark: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.mark

    /** Field outlines and idle page dots. */
    val Edge: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.edge
    val SwitchOff: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.switchOff
    val KeyBoard: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.keyBoard
    val Key: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.key
    val KeyFunction: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.keyFunction
    val KeyPressed: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.keyPressed

    /** The tab bar. Its colours are Apple's: the glass is drawn at 82%, and the greys are the ones for increased contrast. */
    val Glass: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.glass
    val TabIdle: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.tabIdle

    /** Apple's blue is a little pale for small letters, so whoever asks for larger text gets the version for increased contrast. */
    val TabOpen: Color
        @Composable @ReadOnlyComposable get() = if (!LocalLargerText.current) Blue else if (LocalPalette.current.dark) BlueNight else BlueDay

    /** The icon or letter colour for a filled shape. */
    @Composable @ReadOnlyComposable
    fun on(fill: Color): Color = if (fill == Green || fill == Yellow) Forest else Title
}

object SafetySpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val screen = 24.dp
    val section = 32.dp

    /** Above and below the words of a row. With a title and one line of help that makes a row of 72. */
    val row = 13.dp

    val tabBar = 56.dp

    /** The floating tab bar, plus air under it and above it, so the last row can always scroll clear. */
    val tabBarClearance = tabBar + 8.dp + 24.dp
}

object SafetyShape {
    val Key = RoundedCornerShape(8.dp)
    val Field = RoundedCornerShape(16.dp)
    val Avatar = RoundedCornerShape(20.dp)
    val Card = RoundedCornerShape(24.dp)
    val Hero = RoundedCornerShape(28.dp)
    val Sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val Message = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 8.dp)
    val MyMessage = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 8.dp, bottomStart = 24.dp)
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
    letterSpacing = (-0.02).em, lineBreak = LineBreak.Heading,
    lineHeightStyle = CenteredLine, platformStyle = NoFontPadding,
)

private fun text(size: Float, line: Float, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = TextFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = if (size >= 18f) (-0.01).em else 0.em, lineBreak = LineBreak.Heading,
    lineHeightStyle = CenteredLine, platformStyle = NoFontPadding,
)

/**
 * The type scale, with the "Larger text" column of the handoff sheet when [larger] is on.
 *
 * It also follows Android's own font size. Reading text grows all the way with it. Headlines are
 * already big, so they stop at [DISPLAY_LIMIT] and never push the message off the screen.
 *
 * Everything the app says is a sentence or two, so it is broken into lines of about the same length, and no word is left
 * alone on the last one. Only what somebody else wrote is broken the way a chat does it.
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
        titleMedium = text(size(18, 23), size(24, 31), FontWeight.SemiBold),   // rows, buttons
        titleSmall = text(size(16, 21), size(22, 29), FontWeight.SemiBold),    // chips, small buttons
        bodyLarge = text(size(18, 23), size(26, 34)),                          // all reading text
        bodyMedium = text(size(18, 23), size(28, 36)).copy(lineBreak = LineBreak.Simple),   // a quoted message, with room for the marker
        bodySmall = text(size(16, 21), size(22, 29)),                          // supporting text
        labelMedium = text(size(14, 16), size(18, 20), FontWeight.Medium),     // chart labels only
        labelSmall = text(size(12, 14), size(14, 16), FontWeight.SemiBold),    // tab bar only
    )
}

private const val DISPLAY_LIMIT = 1.3f
