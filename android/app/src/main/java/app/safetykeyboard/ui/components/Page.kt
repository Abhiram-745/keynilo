package app.safetykeyboard.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType

/** One column that scrolls, kept to a readable width, with 24 dp at the sides. [top] is the space under the status bar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScrollPage(
    top: Dp,
    bottom: Dp,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    overNavigation: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val covered = with(LocalDensity.current) { bottom.toPx() + if (overNavigation) WindowInsets.navigationBars.getBottom(this) else 0 }
    val clear = remember(covered) { ClearOfTheBar(covered) }
    // The page ends where the keyboard starts, so the box that someone types in moves up to stay in view.
    Box(modifier.fillMaxSize().background(SafetyColor.Page).imePadding()) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides clear) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = ReadingWidth).fillMaxWidth().statusBarsPadding().padding(horizontal = SafetySpace.screen)) {
                    Spacer(Modifier.height(top))
                    content()
                    Spacer((if (overNavigation) Modifier.navigationBarsPadding() else Modifier).height(bottom))
                }
            }
        }
        // Rows slide under this instead of running through the clock and the battery.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(SafetyColor.Page))
    }
}

/**
 * With a keyboard or a switch, focus moves by itself and the page scrolls after it. The bottom of the page is covered
 * by the tab bar, so stop above that, or the focused row would be hidden.
 */
@OptIn(ExperimentalFoundationApi::class)
private class ClearOfTheBar(private val covered: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val room = containerSize - covered
        return when {
            offset >= 0 && offset + size <= room -> 0f
            offset < 0 || size > room -> offset
            else -> offset + size - room
        }
    }
}

/**
 * False on a small phone with large text. Buttons that stay at the bottom would then leave no room for the words that
 * explain them, so they move to the end of the page instead.
 */
@Composable
fun roomForPinnedButtons(): Boolean = !LocalLargerText.current || LocalWindowInfo.current.containerDpSize.height >= 700.dp

/** False when two cards side by side would be too narrow for the longest words in them. */
@Composable
fun roomForTwo(): Boolean = LocalWindowInfo.current.containerDpSize.width / LocalDensity.current.fontScale >= 250.dp

/** On a page that is a tab for most people, and one of its own for whoever has no tabs. */
@Composable
fun BackRow(onBack: (() -> Unit)?) {
    if (onBack == null) return
    BackButton(onClick = onBack)
    Spacer(Modifier.height(20.dp))
}

/** A page of its own, with a back button and a title. */
@Composable
fun DetailPage(title: String, onBack: () -> Unit, intro: String? = null, content: @Composable ColumnScope.() -> Unit) = ScrollPage(top = 8.dp, bottom = 32.dp) {
    BackButton(onClick = onBack)
    Spacer(Modifier.height(20.dp))
    PageTop(title, intro)
    content()
}

/** A box to type in. The label stays above it, so it is still there once something has been typed. */
@Composable
fun SafetyField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    problem: String? = null,
    minHeight: Dp = 56.dp,
    singleLine: Boolean = true,
    options: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Column(modifier) {
        Text(label, style = SafetyType.titleSmall, color = SafetyColor.Title)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value, onChange,
            Modifier.fillMaxWidth().semantics {
                contentDescription = label
                if (problem != null) error(problem)
            },
            // Lines of equal length would jump about while someone types.
            textStyle = SafetyType.bodyLarge.copy(color = SafetyColor.Ink, lineBreak = LineBreak.Simple), cursorBrush = SolidColor(SafetyColor.Accent),
            singleLine = singleLine, keyboardOptions = options, keyboardActions = actions, interactionSource = source,
        ) { field ->
            Row(
                Modifier
                    .heightIn(min = minHeight)
                    .background(SafetyColor.Page, SafetyShape.Field)
                    .border(if (focused) 2.5.dp else 1.5.dp, if (focused) SafetyColor.Accent else SafetyColor.Edge, SafetyShape.Field)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(hint, style = SafetyType.bodyLarge, color = SafetyColor.Grey)
                    field()
                }
            }
        }
        if (problem != null) Text(problem, Modifier.padding(top = 6.dp), style = SafetyType.bodySmall, color = SafetyColor.Title)
    }
}
