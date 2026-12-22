package app.safetykeyboard.ui.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val Colors = lightColorScheme(
    primary = SafetyColor.Green, onPrimary = SafetyColor.Forest,
    primaryContainer = SafetyColor.Green, onPrimaryContainer = SafetyColor.Forest,
    secondary = SafetyColor.Forest, onSecondary = SafetyColor.Green,
    secondaryContainer = SafetyColor.Mint, onSecondaryContainer = SafetyColor.Forest,
    tertiary = SafetyColor.YellowSoft, onTertiary = SafetyColor.Forest,
    background = SafetyColor.White, onBackground = SafetyColor.Ink,
    surface = SafetyColor.White, onSurface = SafetyColor.Ink,
    surfaceVariant = SafetyColor.Mint, onSurfaceVariant = SafetyColor.Grey,
    surfaceContainerLow = SafetyColor.White, surfaceContainer = SafetyColor.Mint,
    surfaceTint = SafetyColor.White,
    outline = SafetyColor.Edge, outlineVariant = SafetyColor.Line,
    scrim = SafetyColor.Scrim,
)

private val MaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(16.dp), medium = SafetyShape.Card,
    large = SafetyShape.Hero, extraLarge = RoundedCornerShape(32.dp),
)

/** True when the in-app "Larger text" switch is on. Layouts use it to stack things that no longer fit side by side. */
val LocalLargerText = staticCompositionLocalOf { false }

@Composable
fun SafetyTheme(largerText: Boolean = false, content: @Composable () -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    val type = remember(largerText, fontScale) { safetyTypography(largerText, fontScale) }
    MaterialTheme(colorScheme = Colors, typography = type, shapes = MaterialShapes) {
        CompositionLocalProvider(
            LocalLargerText provides (largerText || fontScale > 1.25f),
            LocalContentColor provides SafetyColor.Ink,
            LocalTextSelectionColors provides TextSelectionColors(SafetyColor.Forest, SafetyColor.Green.copy(alpha = .5f)),
            content = content,
        )
    }
}

val SafetyType: Typography
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography
