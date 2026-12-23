package app.safetykeyboard.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.art.AdviceIcon
import app.safetykeyboard.ui.art.ProtectionLandscape
import app.safetykeyboard.ui.art.QuietScene
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.SkyLight
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.art.SpotImage
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.FitLabel
import app.safetykeyboard.ui.components.IconChip
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RevealHeadline
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.SectionTitle
import app.safetykeyboard.ui.components.pressable
import app.safetykeyboard.ui.components.roomForTwo
import app.safetykeyboard.ui.components.tightLines
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyMotion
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
fun HomeScreen(
    data: HomeData,
    actions: HomeActions,
    privacyKey: @Composable () -> Unit = { SpotImage(Spot.Key, Modifier.fillMaxSize()) },
) = ScrollPage(top = 8.dp, bottom = SafetySpace.tabBarClearance) {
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
        Box(
            Modifier.pressable(CircleShape, onClick = actions.bell).size(48.dp).semantics {
                contentDescription = if (data.unseen) "Alerts, something new" else "Alerts"
            }, Alignment.Center,
        ) {
            SpotIcon(Spot.Bell, size = 39.dp, delayMs = if (data.unseen) 180 else null)
            if (data.unseen) {
                Box(Modifier.align(Alignment.TopEnd).offset((-2).dp, 4.dp).size(14.dp).background(SafetyColor.Page, CircleShape), Alignment.Center) {
                    Box(Modifier.size(10.dp).background(Color(0xFFEB5739), CircleShape))
                }
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    ProtectionCard(data.protection, actions.protection)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth()) {
        QuickAction("People", 0, Modifier.weight(1f), actions.people) { SpotImage(Spot.People, Modifier.fillMaxSize()) }
        QuickAction("Get help", 1, Modifier.weight(1f), actions.help) { SpotImage(Spot.Support, Modifier.fillMaxSize()) }
        QuickAction("Privacy", 2, Modifier.weight(1f), actions.privacy, privacyKey)
    }
    Spacer(Modifier.height(12.dp))
    if (data.model !is ModelState.Unsupported && data.model !is ModelState.Ready) {
        ModelRow(data.model, data.offline, actions.model)
        Spacer(Modifier.height(12.dp))
    }
    val today = data.week.last().checked
    val started = data.flagged > 0 || data.week.any { it.checked > 0 }
    // Two big zeros say nothing to someone who has only just begun. The week card has words for that.
    if (!started) Unit
    else if (roomForTwo()) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(today, Spot.Chats, "message${plural(today)} checked today", Modifier.weight(1f).fillMaxHeight())
        Stat(data.flagged, Spot.Pause, "flagged this week", Modifier.weight(1f).fillMaxHeight())
    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(today, Spot.Chats, "message${plural(today)} checked today", Modifier.fillMaxWidth())
        Stat(data.flagged, Spot.Pause, "flagged this week", Modifier.fillMaxWidth())
    }
    if (started) Spacer(Modifier.height(12.dp))
    WeekCard(data.week)
    Section("Recent alerts", card = data.alerts.isEmpty(), link = if (data.alerts.isEmpty()) null else "See all", onLink = actions.bell)
    if (data.alerts.isEmpty()) NothingYet() else Rows(data.alerts.take(3), Alert::id) { AlertRow(it, data.now) { actions.alert(it) } }
}

private fun plural(n: Int) = if (n == 1) "" else "s"

@Composable
private fun ProtectionCard(protection: Protection, onClick: () -> Unit) {
    val wide = LocalLargerText.current
    val on = protection == Protection.On
    val dark = LocalPalette.current.dark
    val title = if (dark) Color(0xFFC3FA9F) else SafetyColor.Forest
    val body = if (dark) SafetyColor.White else Color(0xFF103629)
    val still = LocalReducedMotion.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed && !still) 1f else 0f, SafetyMotion.toggle(), label = "valley depth")
    Box(
        Modifier.pressable(SafetyShape.Hero, source = source, label = if (on) "Review protection settings" else null, onClick = onClick)
            .fillMaxWidth().clip(SafetyShape.Hero).semantics(mergeDescendants = true) {},
    ) {
        ProtectionLandscape(Modifier.matchParentSize()) { depth }
        Column(Modifier.fillMaxWidth().heightIn(min = 154.dp).padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 26.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RevealHeadline(protection.lines, SafetyType.headlineMedium, color = title, reveal = false)
                    if (!wide) Text(protection.help, Modifier.padding(top = 8.dp), style = SafetyType.bodySmall, color = body)
                }
                Box(Modifier.size(if (wide) 86.dp else 114.dp), Alignment.Center) {
                    SkyLight(dark, Modifier.matchParentSize()) { depth }
                }
            }
            if (wide) Text(protection.help, Modifier.padding(top = 8.dp), style = SafetyType.bodyLarge, color = body)
        }
    }
}

@Composable
private fun QuickAction(label: String, index: Int, modifier: Modifier, onClick: () -> Unit, art: @Composable () -> Unit) {
    val still = LocalReducedMotion.current
    val entry = rememberEntrance(100 + index * 55)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressure by animateFloatAsState(if (pressed && !still) 1f else 0f, SafetyMotion.toggle(), label = "quick action")
    Column(
        modifier.pressable(SafetyShape.Card, source = source, onClick = onClick).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp).graphicsLayer {
            val remaining = 1f - entry.value
            rotationZ = (if (index == 1) 1f else -1f) * (14f * remaining + 9f * pressure)
            rotationX = -24f * pressure
            translationY = size.height * .32f * remaining
            scaleX = 1f - .44f * remaining - .09f * pressure
            scaleY = scaleX
            alpha = (entry.value * 2f).coerceIn(0f, 1f)
        }) { art() }
        Spacer(Modifier.height(6.dp))
        FitLabel(label, SafetyType.titleSmall, SafetyColor.Title)
    }
}

@Composable
private fun Stat(number: Int, icon: Spot, label: String, modifier: Modifier) {
    Column(
        modifier.background(SafetyColor.Card, SafetyShape.Card).padding(start = 20.dp, end = 18.dp, top = 10.dp, bottom = 14.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Count(number, SafetyType.displayMedium, Modifier.weight(1f))
            if (number < 100 && !LocalLargerText.current) SpotImage(icon, Modifier.size(34.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = SafetyType.bodySmall, color = SafetyColor.Grey)
    }
}

/** Reveal digits through a rolling window. The label is always the actual count, including
 * for TalkBack, and the layout reserves its final width before the first animation frame. */
@Composable
private fun Count(value: Int, style: TextStyle, modifier: Modifier = Modifier) {
    val pop = rememberEntrance(135, tween(560, easing = LinearEasing))
    val text = value.toString()
    var layout by remember(value) { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text, style = style, color = SafetyColor.Title, maxLines = 1,
        autoSize = TextAutoSize.StepBased(maxFontSize = style.fontSize),
        onTextLayout = { layout = it },
        modifier = modifier.tightLines(style).drawWithContent {
            val result = layout
            if (pop.value >= 1f || result == null) drawContent() else {
                for (i in text.indices) {
                    val bounds = result.getBoundingBox(i)
                    val stage = (1.4f * pop.value - .4f * i / text.lastIndex.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val rise = 1f - SafetyMotion.Emphasised.transform(stage)
                    clipRect(bounds.left, 0f, bounds.right, size.height) {
                        translate(top = rise * size.height) { this@drawWithContent.drawContent() }
                    }
                }
            }
        },
    )
}

@Composable
private fun WeekCard(week: List<StatsStore.Day>) {
    val total = week.sumOf { it.checked }
    Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("This week", Modifier.weight(1f).alignByBaseline())
            if (total > 0) DisplayText("$total", Modifier.alignByBaseline(), style = SafetyType.headlineMedium, color = SafetyColor.Title)
        }
        Text(
            if (total > 0) "Messages checked per\u00A0day" else "Nothing checked yet. Soon you’ll see how many messages we looked at.",
            style = SafetyType.bodySmall, color = SafetyColor.Grey,
        )
        Spacer(Modifier.height(if (total > 0) 12.dp else 16.dp))
        val most = week.maxOf { it.checked }.coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {
                if (total > 0) contentDescription = week.withIndex().joinToString(", ") { (i, d) -> "${dayName(d, i == week.lastIndex, long = true)} ${d.checked}" }
            },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom,
        ) {
            week.forEachIndexed { i, day -> Bar(day, day.checked.toFloat() / most, i, today = i == week.lastIndex, Modifier.weight(1f), number = total > 0) }
        }
    }
}

private fun dayName(day: StatsStore.Day, today: Boolean, long: Boolean = false) =
    if (today) "Today" else day.date.format(DateTimeFormatter.ofPattern(if (long) "EEEE" else "EEE", Locale.UK))

@Composable
private fun Bar(day: StatsStore.Day, share: Float, index: Int, today: Boolean, modifier: Modifier, number: Boolean) {
    val pop = rememberEntrance(200 + 35 * index)
    // The type scale stops the axis labels from growing wider than their bar.
    val style = SafetyType.labelMedium.let { if (LocalLargerText.current) it.copy(fontSize = it.fontSize * .78f, letterSpacing = it.letterSpacing) else it }

    /** Stays over the middle of its bar, even where it is wider than that. */
    @Composable
    fun Label(text: String) = Text(
        text, Modifier.wrapContentWidth(unbounded = true), style = style, color = if (today) SafetyColor.Title else SafetyColor.Grey,
        fontWeight = if (today) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false,
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (number) {
            Label("${day.checked}")
            Spacer(Modifier.height(4.dp))
        }
        Box(
            Modifier.fillMaxWidth().height((BAR_MAX * share).coerceAtLeast(6.dp))
                .graphicsLayer {
                    transformOrigin = TransformOrigin(.5f, 1f)
                    scaleY = pop.value
                }
                .background(if (day.checked == 0) SafetyColor.Line else if (today) SafetyColor.Accent else SafetyColor.Bar, RoundedCornerShape(if (day.checked == 0) 3.dp else 9.dp)),
        )
        Spacer(Modifier.height(4.dp))
        Label(dayName(day, today))
    }
}

private val BAR_MAX: Dp = 78.dp

@Composable
private fun ModelRow(state: ModelState, offline: Boolean, onClick: () -> Unit) {
    val (title, help) = when (state) {
        is ModelState.Downloading -> "Getting the smarter checker" to "${state.percent()}% done. Built-in rules are checking until then"
        is ModelState.Waiting -> "Smarter checker waiting" to
            (if (offline) "You’re offline. " else "") + if (state.wifiOnly) "It will carry on when you’re on Wi‑Fi" else "It will carry on when you’re online"
        is ModelState.Verifying -> "Checking the download" to "Nearly done"
        is ModelState.Paused -> "Smarter checker paused" to "${state.percent()}% done. Tap to carry on"
        is ModelState.Failed -> "The download stopped" to "Built-in rules are still checking. Tap to try again"
        else -> "Add the smarter checker" to if (offline) "Built-in rules are checking. You can add it when you’re online" else "Built-in rules are checking for now"
    }
    RowCard(rows = listOf {
        LinkRow(title, help, leading = { DownloadChip(if (state is ModelState.Verifying) 1f else state.percent() / 100f) }, onClick = onClick)
    })
}

/** The chip wears the ring from the download page. The words next to it say the same for people who do not see it. */
@Composable
private fun DownloadChip(done: Float) {
    val track = SafetyColor.Line
    val ink = SafetyColor.Accent
    IconChip(
        SafetyIcons.Download,
        Modifier.drawWithContent {
            drawContent()
            if (done <= 0f) return@drawWithContent
            val width = 3.dp.toPx()
            val box = Size(size.width - width, size.height - width)
            drawArc(track, 0f, 360f, false, Offset(width / 2, width / 2), box, style = Stroke(width))
            drawArc(ink, -90f, 360f * done, false, Offset(width / 2, width / 2), box, style = Stroke(width, cap = StrokeCap.Round))
        },
    )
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
        leading = { AdviceIcon(Explain.category(alert.verdict).icon) },
        trailing = ago(alert.time, now), onClick = onClick,
    )
}

/** What a list shows until there is something in it. */
@Composable
fun NothingYet(title: String = "All quiet", text: String = "If a message looks risky, you’ll find it here.") {
    Column(
        Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(horizontal = 24.dp, vertical = 28.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        QuietScene(on = SafetyColor.Card)
        Spacer(Modifier.height(16.dp))
        DisplayText(title, style = SafetyType.titleLarge, color = SafetyColor.Title)
        Spacer(Modifier.height(4.dp))
        Text(text, style = SafetyType.bodyLarge, color = SafetyColor.Grey, textAlign = TextAlign.Center)
    }
}
