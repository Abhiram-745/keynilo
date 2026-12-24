package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.safetykeyboard.connect.Given
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.SegmentedControl
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import app.safetykeyboard.ui.theme.rememberEntrance

/** What the sheet over another app says: the message, and what we think of it. */
@Composable
fun ColumnScope.QuickCheckContent(
    given: Given,
    rulesOnly: Boolean,
    check: suspend (Given, Direction) -> CheckResult?,
    onAsk: () -> Unit,
    onApp: () -> Unit,
    onDone: () -> Unit,
) {
    if (given is Given.Nothing) {
        Waiting(
            if (given.secret) Spot.Key else Spot.Saved,
            if (given.secret) "That’s a password" else "Nothing copied yet",
            if (given.secret) "So we left it alone. Copy the message you’re not sure about, then try again." else "Copy the message you’re not sure about, then try again.",
        )
        Spacer(Modifier.height(20.dp))
        SafetyButton("Paste or type it instead", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onApp)
        Spacer(Modifier.height(12.dp))
        SafetyButton("Done", Modifier.fillMaxWidth(), onClick = onDone)
        return
    }

    var direction by rememberSaveable { mutableStateOf((given as? Given.Words)?.direction ?: Direction.INCOMING) }
    // Kept with the direction that it belongs to, so that an old answer never stands under a new question.
    var answer by remember { mutableStateOf<Pair<Direction, CheckResult>?>(null) }
    LaunchedEffect(given, direction) {
        answer = null
        val asked = direction
        answer = check(given, asked)?.let { asked to it }
    }

    if (given is Given.Words) {
        Text(
            given.text.trim(), Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Message).padding(horizontal = 16.dp, vertical = 12.dp),
            style = SafetyType.bodyLarge, color = SafetyColor.Ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        SegmentedControl(listOf(Direction.INCOMING to "I got it", Direction.OUTGOING to "I wrote it"), direction) { direction = it }
        Spacer(Modifier.height(16.dp))
    }
    val result = answer?.takeIf { it.first == direction }?.second
    if (result == null) {
        Waiting(Spot.Shield, if (given is Given.Picture) "Reading the picture…" else "Checking…", "On this phone. Nothing is sent or saved.")
        Spacer(Modifier.height(12.dp))
    } else key(result) {
        val arrive = rememberEntrance(0, SafetyMotion.slide())
        Column(Modifier.graphicsLayer {
            alpha = arrive.value.coerceIn(0f, 1f)
            translationY = (1f - arrive.value) * 16.dp.toPx()
        }) { Answer(result, rulesOnly, onAsk, where = "in the app") }
        Spacer(Modifier.height(12.dp))
    }
    SafetyButton("Open in Safety Keyboard", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onApp)
    Spacer(Modifier.height(12.dp))
    SafetyButton("Done", Modifier.fillMaxWidth(), onClick = onDone)
}

@Composable
private fun Waiting(spot: Spot, title: String, text: String) = Row(
    Modifier.fillMaxWidth().heightIn(min = 104.dp).background(SafetyColor.Card, SafetyShape.Card).padding(20.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
) {
    SpotIcon(spot, delayMs = 70)
    TwoLines(title, text, Modifier.weight(1f))
}
