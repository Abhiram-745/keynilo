package app.safetykeyboard.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.times
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import kotlinx.coroutines.delay

/**
 * Headline lines are set closer together than the letters are tall. Compose then adds the difference back above the
 * first line and below the last one, which pushes everything under a headline down. This takes it off again, so a
 * headline is exactly as high as the design says. Nothing is cut off: letters may reach outside their box.
 */
fun Modifier.tightLines(style: TextStyle): Modifier = layout { measurable, constraints ->
    val line = style.lineHeight.toPx()
    val text = measurable.measure(constraints.copy(minHeight = 0))
    val height = ((text.height / line).toInt().coerceAtLeast(1) * line).roundToInt().coerceAtLeast(constraints.minHeight)
    layout(text.width, height) { text.place(0, (height - text.height) / 2) }
}

/** The style, made just small enough for the longest of [lines] to fit in [room] pixels. */
fun TextMeasurer.fit(lines: List<String>, style: TextStyle, room: Float): TextStyle {
    var fitted = style
    // More than once, because Android enlarges big letters less than small ones, so half the size is not half the width.
    repeat(12) {
        val widest = lines.maxOf { measure(it, fitted, maxLines = 1, softWrap = false).size.width }
        if (widest < room || widest == 0) return fitted
        val by = (room / widest * .995f).coerceAtLeast(.3f)
        fitted = fitted.copy(fontSize = fitted.fontSize * by, lineHeight = fitted.lineHeight * by)
    }
    return fitted
}

/**
 * Text that never breaks inside a word. With large text a long word can be wider than its box, and Android then splits
 * it anywhere. Here the text gets just small enough for its longest word instead.
 */
@Composable
fun WholeWords(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    if (!LocalLargerText.current) return Text(text, modifier, style = style, color = color)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val room = constraints.maxWidth.toFloat()
        val fitted = remember(text, style, density, room) { measurer.fit(text.split(' '), style, room) }
        Text(text, style = fitted, color = color)
    }
}

/** One short label that shrinks instead of breaking in the middle of a word. Labels that stand [among] others all get the size of the longest. */
@Composable
fun FitLabel(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, among: List<String> = listOf(text)) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val room = constraints.maxWidth.toFloat()
        val fitted = remember(among, style, density, room) { measurer.fit(among, style, room) }
        Text(text, style = fitted, color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
fun DisplayText(
    text: String, modifier: Modifier = Modifier, style: TextStyle, color: Color = SafetyColor.Title,
    maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip,
) = Text(text, modifier.tightLines(style), color, maxLines = maxLines, overflow = overflow, style = style)

/**
 * A headline that rises out of its own line, one line at a time. The lines are broken by hand, so if one of them does
 * not fit (a narrow phone, large text) all of them shrink together by the same amount.
 */
@Composable
fun RevealHeadline(lines: List<String>, style: TextStyle, modifier: Modifier = Modifier, startMs: Int = 160, stepMs: Int = 80, color: Color = SafetyColor.Title, reveal: Boolean = true) {
    val still = LocalReducedMotion.current || !reveal
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val room = with(density) { maxWidth.toPx() }
        val fitted = remember(lines, style, density, room) { measurer.fit(lines, style, room) }
        Column(
            Modifier.clearAndSetSemantics {
                heading()
                contentDescription = lines.joinToString(" ")
            },
        ) {
            lines.forEachIndexed { i, line ->
                val y = remember { Animatable(if (still) 0f else 1.12f) }
                LaunchedEffect(Unit) {
                    if (y.value != 0f) {
                        delay(startMs + i * stepMs.toLong())
                        y.animateTo(0f, SafetyMotion.slide())
                    }
                }
                // Tight line heights let letters reach outside their line, so the window is a little taller than the line.
                Box(
                    Modifier.drawWithContent {
                        val slack = 8.dp.toPx()
                        if (y.value == 0f) drawContent() else clipRect(-slack, -slack, size.width + slack, size.height + slack) { this@drawWithContent.drawContent() }
                    },
                ) {
                    Text(
                        line, style = fitted, color = color, maxLines = 1, softWrap = false,
                        modifier = Modifier.tightLines(fitted).graphicsLayer {
                            translationY = (size.height + 8.dp.toPx()) * y.value
                            alpha = if (y.value > 1.1f) 0f else 1f
                        },
                    )
                }
            }
        }
    }
}
