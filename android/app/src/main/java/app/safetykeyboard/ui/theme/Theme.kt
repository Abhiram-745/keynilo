package app.safetykeyboard.ui.theme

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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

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

/** Follows the phone's dark theme. */
@Composable
fun SafetyTheme(largerText: Boolean = false, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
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

val SafetyType: Typography
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography
