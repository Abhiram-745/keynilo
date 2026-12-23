package app.safetykeyboard.ui.theme

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import app.safetykeyboard.R
import app.safetykeyboard.data.Appearance

private fun materialColors(p: Palette) = (if (p.dark) darkColorScheme() else lightColorScheme()).copy(
    primary = SafetyColor.Green, onPrimary = SafetyColor.Forest,
    primaryContainer = SafetyColor.Green, onPrimaryContainer = SafetyColor.Forest,
    secondary = p.accent, onSecondary = p.onAccent,
    secondaryContainer = p.card, onSecondaryContainer = p.title,
    tertiary = p.warn, onTertiary = p.title,
    background = p.page, onBackground = p.ink,
    surface = p.page, onSurface = p.ink,
    surfaceVariant = p.card, onSurfaceVariant = p.grey,
    surfaceContainerLow = p.page, surfaceContainer = p.card,
    surfaceTint = p.page,
    outline = p.edge, outlineVariant = p.line,
    scrim = SafetyColor.Scrim,
)

private val LightColors = materialColors(LightPalette)
private val DarkColors = materialColors(DarkPalette)

private val MaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(16.dp), medium = SafetyShape.Card,
    large = SafetyShape.Hero, extraLarge = RoundedCornerShape(32.dp),
)

/** True when the in-app "Larger text" switch is on. Layouts use it to stack things that no longer fit side by side. */
val LocalLargerText = staticCompositionLocalOf { false }

fun Appearance.isDark(phone: Configuration): Boolean = when (this) {
    Appearance.SYSTEM -> phone.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    Appearance.LIGHT -> false
    Appearance.DARK -> true
}

@Composable
@ReadOnlyComposable
fun Appearance.isDark(): Boolean = isDark(LocalConfiguration.current)

@Composable
fun SafetyTheme(largerText: Boolean = false, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) = SameNight(dark) {
    val fontScale = LocalDensity.current.fontScale
    val type = remember(largerText, fontScale) { safetyTypography(largerText, fontScale) }
    val palette = if (dark) DarkPalette else LightPalette
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = type, shapes = MaterialShapes) {
        CompositionLocalProvider(
            LocalLargerText provides (largerText || fontScale > 1.25f),
            LocalPalette provides palette,
            LocalContentColor provides palette.ink,
            LocalTextSelectionColors provides TextSelectionColors(palette.accent, SafetyColor.Green.copy(alpha = .5f)),
            content = content,
        )
    }
}

/**
 * The pictures have a day and a night version, and Android picks one by the phone's own setting. When the person has
 * chosen otherwise in the app, everything below here gets to see a phone with that setting.
 */
@Composable
private fun SameNight(dark: Boolean, content: @Composable () -> Unit) {
    val phone = LocalConfiguration.current
    val context = LocalContext.current
    val asked = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    val same = dark == isSystemInDarkTheme()
    val ours = remember(phone, asked, same) { if (same) phone else Configuration(phone).apply { uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or asked } }
    val themed = remember(context, asked, same) {
        if (same) context else ContextThemeWrapper(context, R.style.Theme_Safety).apply {
            applyOverrideConfiguration(Configuration().apply { fontScale = 0f; uiMode = asked })   // 0: leave the size of the text alone
        }
    }
    // One place for both cases, or a change of theme would throw away the page that is open.
    CompositionLocalProvider(LocalConfiguration provides ours, LocalContext provides themed, LocalResources provides themed.resources, content = content)
}

val SafetyType: Typography
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography
