package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.Mood
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.CircleButton
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.FitLabel
import app.safetykeyboard.ui.components.IconChip
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RevealHeadline
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.SectionTitle
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.components.pressable
import app.safetykeyboard.ui.components.roomForTwo
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType
import app.safetykeyboard.ui.theme.rememberEntrance
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the big card says. It must never claim more than is really switched on. */
enum class Protection(val lines: List<String>, val help: String) {
    On(listOf("Protection", "is on"), "Checked on this phone"),
    Partly(listOf("Partly", "on"), "Tap to see what is off"),
    Off(listOf("Protection", "is off"), "Tap to switch it on"),
    Unfinished(listOf("Nearly", "there"), "Tap to finish setting up"),
}

data class HomeData(
    val name: String,
    val protection: Protection,
    val week: List<StatsStore.Day>,
    val alerts: List<Alert>,
    val unseen: Boolean,
    val now: Long,
    val model: ModelState = ModelState.Unsupported,
    val offline: Boolean = false,
) {
    val flagged: Int get() = alerts.count { now - it.time < 7 * 86_400_000L }
}

class HomeActions(
    val name: () -> Unit = {},
    val bell: () -> Unit = {},
    val protection: () -> Unit = {},
    val people: () -> Unit = {},
    val help: () -> Unit = {},
    val privacy: () -> Unit = {},
    val model: () -> Unit = {},
    val alert: (Alert) -> Unit = {},
)

@Composable
fun HomeScreen(data: HomeData, actions: HomeActions) = ScrollPage(top = 8.dp, bottom = SafetySpace.tabBarClearance) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).pressable(CircleShape, label = "Change your name", onClick = actions.name),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp).background(SafetyColor.Green, CircleShape), Alignment.Center) {
                val initial = data.name.firstOrNull()?.uppercase()
                if (initial == null) Icon(SafetyIcons.Person, null, Modifier.size(24.dp), SafetyColor.Forest)
                else DisplayText(initial, style = SafetyType.titleLarge, color = SafetyColor.Forest)
            }
            DisplayText("Hi ${data.name.ifEmpty { "there" }}", style = SafetyType.titleLarge, color = SafetyColor.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        Box {
            CircleButton(SafetyIcons.Bell, if (data.unseen) "Alerts, something new" else "Alerts", onClick = actions.bell)
            if (data.unseen) {
                Box(Modifier.align(Alignment.TopEnd).offset((-11).dp, 11.dp).size(14.dp).background(SafetyColor.Card, CircleShape), Alignment.Center) {
                    Box(Modifier.size(10.dp).background(SafetyColor.Yellow, CircleShape))
                }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
    ProtectionCard(data.protection, actions.protection)
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth()) {
        QuickAction(SafetyIcons.People, "People", Modifier.weight(1f), actions.people)
        QuickAction(SafetyIcons.Heart, "Get help", Modifier.weight(1f), actions.help)
        QuickAction(SafetyIcons.Lock, "Privacy", Modifier.weight(1f), actions.privacy)
    }
    Spacer(Modifier.height(16.dp))
    if (data.model !is ModelState.Unsupported && data.model !is ModelState.Ready) {
        ModelRow(data.model, data.offline, actions.model)
        Spacer(Modifier.height(12.dp))
    }
    val today = data.week.last().checked
    if (roomForTwo()) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(today, "message${plural(today)} checked today", Modifier.weight(1f).fillMaxHeight())
        Stat(data.flagged, "flagged this week", Modifier.weight(1f).fillMaxHeight())
    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(today, "message${plural(today)} checked today", Modifier.fillMaxWidth())
        Stat(data.flagged, "flagged this week", Modifier.fillMaxWidth())
    }
    Spacer(Modifier.height(12.dp))
    WeekCard(data.week)
    Spacer(Modifier.height(30.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle("Recent alerts", Modifier.weight(1f))
        if (data.alerts.isNotEmpty()) TextLink("See all", style = SafetyType.titleSmall, onClick = actions.bell)
        else Spacer(Modifier.height(48.dp))
    }
    if (data.alerts.isEmpty()) NothingYet() else {
        val recent = data.alerts.take(3)
        recent.forEachIndexed { i, alert ->
            AlertRow(alert, data.now) { actions.alert(alert) }
            if (i < recent.lastIndex) Divider()
        }
    }
}

private fun plural(n: Int) = if (n == 1) "" else "s"

/** The mascot has a place of its own: inside the card, in the middle of its height, with the card's padding around it. */
@Composable
private fun ProtectionCard(protection: Protection, onClick: () -> Unit) {
    val wide = LocalLargerText.current   // larger words need the whole width, so they go under the mascot
    Column(
        Modifier
            .pressable(SafetyShape.Hero, enabled = protection != Protection.On, onClick = onClick)
            .fillMaxWidth()
            .heightIn(min = 150.dp)
            .background(SafetyColor.Hero, SafetyShape.Hero)
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).align(Alignment.Top).padding(end = if (wide) 12.dp else 0.dp)) {
                RevealHeadline(protection.lines, SafetyType.headlineMedium, color = SafetyColor.Green, reveal = false)
                if (!wide) Text(protection.help, Modifier.padding(top = 8.dp), style = SafetyType.bodyLarge, color = SafetyColor.White)
            }
            Mascot(Modifier.width(if (wide) 78.dp else 98.dp), if (protection == Protection.On) Mood.On else Mood.Resting)
        }
        if (wide) Text(protection.help, Modifier.padding(top = 8.dp), style = SafetyType.bodyLarge, color = SafetyColor.White)
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        Column(Modifier.pressable(SafetyShape.Card, onClick = onClick).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(64.dp).background(SafetyColor.Green, CircleShape), Alignment.Center) {
                Icon(icon, null, Modifier.size(28.dp), SafetyColor.Forest)
            }
            Spacer(Modifier.height(8.dp))
            FitLabel(label, SafetyType.titleSmall, SafetyColor.Title)
        }
    }
}

@Composable
private fun Stat(number: Int, label: String, modifier: Modifier) {
    Column(
        modifier.background(SafetyColor.Card, SafetyShape.Card).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        DisplayText("$number", style = SafetyType.displayMedium, color = SafetyColor.Title, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(label, style = SafetyType.bodySmall, color = SafetyColor.Grey)
    }
}

@Composable
private fun WeekCard(week: List<StatsStore.Day>) {
    val total = week.sumOf { it.checked }
    Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(20.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                SectionTitle("This week")
                Text("Messages checked per\u00A0day", style = SafetyType.bodySmall, color = SafetyColor.Grey)
            }
            DisplayText("$total", style = SafetyType.headlineMedium, color = SafetyColor.Title)
        }
        Spacer(Modifier.height(11.dp))
        val most = week.maxOf { it.checked }.coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {
                contentDescription = week.withIndex().joinToString(", ") { (i, d) -> "${dayName(d, i == week.lastIndex, long = true)} ${d.checked}" }
            },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom,
        ) {
            week.forEachIndexed { i, day -> Bar(day, day.checked.toFloat() / most, i, today = i == week.lastIndex, Modifier.weight(1f)) }
        }
    }
}

private fun dayName(day: StatsStore.Day, today: Boolean, long: Boolean = false) =
    if (today) "Today" else day.date.format(DateTimeFormatter.ofPattern(if (long) "EEEE" else "EEE", Locale.UK))

@Composable
private fun Bar(day: StatsStore.Day, share: Float, index: Int, today: Boolean, modifier: Modifier) {
    val pop = rememberEntrance(200 + 35 * index)
    val weight = if (today) FontWeight.Bold else FontWeight.Medium
    val ink = if (today) SafetyColor.Title else SafetyColor.Grey
    // The type scale stops the axis labels from growing wider than their bar.
    val label = SafetyType.labelMedium.let { if (LocalLargerText.current) it.copy(fontSize = it.fontSize * .78f, letterSpacing = it.letterSpacing) else it }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${day.checked}", style = label, color = ink, fontWeight = weight, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.fillMaxWidth().height((BAR_MAX * share).coerceAtLeast(6.dp))
                .graphicsLayer {
                    transformOrigin = TransformOrigin(.5f, 1f)
                    scaleY = pop.value
                }
                .background(if (day.checked == 0) SafetyColor.Line else if (today) SafetyColor.Accent else SafetyColor.Bar, RoundedCornerShape(if (day.checked == 0) 3.dp else 9.dp)),
        )
        Spacer(Modifier.height(5.dp))
        Text(dayName(day, today), style = label, color = ink, fontWeight = weight, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
    }
}

private val BAR_MAX: Dp = 78.dp

@Composable
private fun ModelRow(state: ModelState, offline: Boolean, onClick: () -> Unit) {
    val (title, help) = when (state) {
        is ModelState.Downloading -> "Getting the smarter checker" to "${state.percent()}% done. Built-in rules are checking until then"
        is ModelState.Waiting -> "Smarter checker is waiting" to
            (if (offline) "You’re offline. " else "") + if (state.wifiOnly) "It will carry on when you’re on Wi‑Fi" else "It will carry on when you’re online"
        is ModelState.Verifying -> "Checking the download" to "Nearly done"
        is ModelState.Paused -> "Smarter checker is paused" to "${state.percent()}% done. Tap to carry on"
        is ModelState.Failed -> "The download stopped" to "Built-in rules are still checking. Tap to try again"
        else -> "Add the smarter checker" to if (offline) "Built-in rules are checking. You can add it when you’re online" else "Built-in rules are checking for now"
    }
    Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(horizontal = 16.dp, vertical = 2.dp)) {
        LinkRow(title, help, leading = { IconChip(SafetyIcons.Download, size = 44.dp, fill = SafetyColor.Page) }, onClick = onClick)
        // The words above say the same for people who do not see it.
        if (state.done > 0 && state !is ModelState.Verifying) Box(Modifier.padding(bottom = 14.dp).fillMaxWidth().height(6.dp).background(SafetyColor.Line, SafetyShape.Pill)) {
            Box(Modifier.fillMaxWidth(state.percent() / 100f).fillMaxHeight().background(SafetyColor.Accent, SafetyShape.Pill))
        }
    }
}

/** Used here and in the full list. */
@Composable
fun AlertRow(alert: Alert, now: Long, onClick: () -> Unit) {
    val summary = Explain.summary(alert)
    LinkRow(
        alert.from.ifBlank { "Unknown sender" },
        when (alert.state) {
            AlertState.OPEN -> summary
            AlertState.FINE -> "$summary · you said it’s fine"
            AlertState.BLOCKED -> "$summary · blocked"
        },
        leading = { IconChip(Explain.category(alert.verdict).icon, fill = SafetyColor.Warn) },
        trailing = ago(alert.time, now), onClick = onClick,
    )
}

@Composable
fun NothingYet() {
    Row(
        Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(20.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        IconChip(SafetyIcons.ShieldCheck, fill = SafetyColor.Page)
        TwoLines("Nothing here", "If a message looks risky, you’ll find it here.", Modifier.weight(1f))
    }
}
