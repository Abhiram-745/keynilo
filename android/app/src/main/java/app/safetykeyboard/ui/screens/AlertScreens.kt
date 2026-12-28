package app.safetykeyboard.ui.screens

import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.ui.art.Actor
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.detect.Policy
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.advice.Help
import app.safetykeyboard.advice.Reason
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.Audience
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Source
import app.safetykeyboard.listen.ChatApps
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.components.BackButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.Divider
import app.safetykeyboard.ui.components.IconChip
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.OutlineCard
import app.safetykeyboard.ui.components.ReadingWidth
import app.safetykeyboard.ui.components.RevealHeadline
import app.safetykeyboard.ui.components.RiskChip
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.WholeWords
import app.safetykeyboard.ui.components.roomForPinnedButtons
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType

@Composable
fun AlertListScreen(alerts: List<Alert>, now: Long, onBack: () -> Unit, week: List<StatsStore.Day> = emptyList(), onOpen: (Alert) -> Unit) =
    DetailPage("Alerts", onBack, "The last 30\u00A0days, only on this phone.") {
        if (alerts.isEmpty()) NothingYet() else Rows(alerts, Alert::id) { AlertRow(it, now) { onOpen(it) } }
        if (week.any { it.checked > 0 }) {
            Spacer(Modifier.height(24.dp))
            WeekCard(week, alerts.count { now - it.time < 7 * 86_400_000L })
        }
    }

class AlertActions(
    val back: () -> Unit = {},
    val block: () -> Unit = {},
    val ask: () -> Unit = {},
    val callSomeone: () -> Unit = {},
    val fine: () -> Unit = {},
    val undo: () -> Unit = {},
    val call: (Help) -> Unit = {},
    /** Reads out what we say about it, and never the message. Null when they don’t want the button. */
    val read: ((String) -> Unit)? = null,
)

/** 06. The words scroll and the buttons stay put, so the ways out are always in the same place. */
@Composable
fun AlertDetailScreen(alert: Alert, marks: List<IntRange>, actions: AlertActions, whose: Audience = Audience.ANYONE, trusted: String? = null) {
    val category = Explain.category(alert.verdict)
    val crisis = alert.verdict.isCrisis
    val advice = Advice.forIncoming(alert.verdict, whose)
    val help = advice.help
    val pinned = roomForPinnedButtons()
    // Upset or threatened people get someone to talk to. For a scam the screen stays as short as the design.
    val showHelp = alert.verdict.needsHelp || alert.verdict.label == Label.HARASSMENT || Explain.reasons(alert.verdict).size == 1 && help.isNotEmpty()

    Column(Modifier.fillMaxSize().background(SafetyColor.Page), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f)) {
            ScrollPage(top = 8.dp, bottom = 0.dp, overNavigation = !pinned) {
                // Calm company, so not for somebody in a crisis, and not where the words need the room.
                val tall = LocalWindowInfo.current.containerDpSize.height >= 760.dp
                Box(Modifier.fillMaxWidth()) {
                    if (pinned && !crisis) Picture(company(alert.verdict), if (tall) 164.dp else 104.dp)
                    BackButton(onClick = actions.back)
                }
                Spacer(Modifier.height(16.dp))
                RiskChip(category.icon, category.title)
                Spacer(Modifier.height(12.dp))
                RevealHeadline(listOf(Explain.headline(alert.verdict)), SafetyType.displayMedium, reveal = false)
                Spacer(Modifier.height(8.dp))
                WholeWords(Explain.sender(alert).keepNumbersWhole(), SafetyType.bodySmall, SafetyColor.Grey)
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Message).padding(horizontal = 20.dp, vertical = 16.dp)
                        .semantics { contentDescription = "The message" },
                ) { MarkedText(alert.text, marks) }
                if (actions.read != null) {
                    Spacer(Modifier.height(12.dp))
                    SafetyButton("Read it to me", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Speaker) { actions.read.invoke(aloud(alert, advice)) }
                }
                if (alert.state == AlertState.OPEN) WhatToDo(advice.steps)
                Section("Why we’re telling you", card = true)
                ReasonCard(Explain.reasons(alert.verdict, alert.text))
                Spacer(Modifier.height(8.dp))
                // So that people can see that the AI is at work, and when it is not.
                Text(
                    if (alert.verdict.source == Source.MODEL) "Checked by the AI on this phone. It can be wrong." else "Checked by the built-in rules on this phone. They can be wrong.",
                    style = SafetyType.bodySmall, color = SafetyColor.Grey,
                )
                if (showHelp) {
                    Section("Talk to someone")
                    Rows(help, Help::text) { line -> LinkRow(line.text.keepNumbersWhole(), null, leading = { SpotIcon(Spot.Call, size = 44.dp) }) { actions.call(line) } }
                    // The button at the bottom is for calling somebody.
                    if (alert.verdict.needsHelp && !crisis && alert.state == AlertState.OPEN) {
                        Spacer(Modifier.height(16.dp))
                        SafetyButton("Block sender", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.block)
                    }
                }
                // The warning may have come too late, and then the first hour counts.
                else if (alert.state != AlertState.FINE && Explain.aboutMoney(alert.verdict)) {
                    Spacer(Modifier.height(12.dp))
                    RowCard(rows = listOf {
                        LinkRow("Already paid or shared a code?", "Call your bank now on 159", leading = { SpotIcon(Spot.Bank, size = 44.dp) }) { actions.call(Advice.bank) }
                    })
                }
                Spacer(Modifier.height(24.dp))
                if (!pinned) AlertButtons(alert, help, actions, whose, trusted)
            }
            // Shows that there is more to read underneath.
            if (pinned) Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp)
                    .background(Brush.verticalGradient(listOf(SafetyColor.Page.copy(alpha = 0f), SafetyColor.Page))),
            )
        }
        if (pinned) {
            Box(Modifier.widthIn(max = ReadingWidth).fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp)) { AlertButtons(alert, help, actions, whose, trusted) }
        }
    }
}

/** The page in the order in which somebody would tell it. */
internal fun aloud(alert: Alert, advice: Advice): String =
    (listOf(Explain.headline(alert.verdict)) + Explain.reasons(alert.verdict, alert.text).map { "${it.title}. ${it.body}" } + "What to do now" + advice.steps)
        .joinToString(" ") { it.trimEnd('.') + "." }

/** Whoever is on the page has just had a message like this one too. */
private fun company(verdict: Verdict) = when {
    Explain.aboutMoney(verdict) -> Actor.Handbag
    verdict.label == Label.HARASSMENT -> Actor.Comfort
    verdict.reasons.any { it in Policy.HIDING } -> Actor.Show
    else -> Actor.Wait
}

@Composable
private fun AlertButtons(alert: Alert, help: List<Help>, actions: AlertActions, whose: Audience, trusted: String?) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    // Most older people would rather talk to somebody than write, and somebody else's view is the best help against a scam.
    val callFirst = whose == Audience.OLDER && trusted != null
    @Composable fun Ask(kind: ButtonKind) =
        if (callFirst) SafetyButton("Call $trusted", Modifier.fillMaxWidth(), kind, SafetyIcons.Phone, onClick = actions.callSomeone)
        else SafetyButton(if (trusted != null) "Ask $trusted" else "Ask someone I trust", Modifier.fillMaxWidth(), kind, onClick = actions.ask)
    if (alert.state == AlertState.OPEN) {
        val callHelp = alert.verdict.needsHelp
        if (callHelp) {
            SafetyButton(help.first().button, Modifier.fillMaxWidth(), icon = SafetyIcons.Phone) { actions.call(help.first()) }
        } else if (callFirst) {
            Ask(ButtonKind.Primary)
        } else {
            SafetyButton("Block sender", Modifier.fillMaxWidth(), onClick = actions.block)
        }
        Spacer(Modifier.height(12.dp))
        if (callFirst && !callHelp) SafetyButton("Block sender", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.block) else Ask(ButtonKind.Secondary)
        Spacer(Modifier.height(12.dp))
        TextLink("It’s fine", onClick = actions.fine)
    } else {
        Row(
            Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconChip(SafetyIcons.Check, fill = SafetyColor.Green)
            WholeWords(if (alert.state == AlertState.FINE) "You said it’s fine" else "Marked as blocked", SafetyType.titleMedium, SafetyColor.Ink, Modifier.weight(1f))
            TextLink("Undo", onClick = actions.undo)
        }
        Spacer(Modifier.height(12.dp))
        Ask(ButtonKind.Secondary)
    }
    if (alert.state != AlertState.OPEN) Spacer(Modifier.height(8.dp))
}

/** A phone number that is split over two lines is hard to read out and to dial. No line begins with a dot either. */
internal fun String.keepNumbersWhole() = replace(Regex("(?<=\\d) (?=\\d)"), "\u00A0").replace(" ·", "\u00A0·")

/** The message with yellow marker behind the risky words: 26 high, 6 round, and 5 of air at each end. */
@Composable
fun MarkedText(text: String, marks: List<IntRange>, modifier: Modifier = Modifier) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val yellow = SafetyColor.Mark
    Text(
        text, style = SafetyType.bodyMedium, color = SafetyColor.Ink, onTextLayout = { layout = it },
        modifier = modifier.drawBehind {
            val result = layout ?: return@drawBehind
            // The layout can be one frame behind the text while the text changes.
            if (result.layoutInput.text.text == text) for (mark in marks) drawMark(result, mark, yellow)
        },
    )
}

private fun DrawScope.drawMark(layout: TextLayoutResult, mark: IntRange, yellow: Color) {
    val last = layout.layoutInput.text.length - 1
    if (mark.first > last) return
    val end = mark.last.coerceAtMost(last)
    val air = 5.dp.toPx()
    for (line in layout.getLineForOffset(mark.first)..layout.getLineForOffset(end)) {
        val from = maxOf(mark.first, layout.getLineStart(line))
        val to = minOf(end + 1, layout.getLineEnd(line, visibleEnd = true))
        if (to <= from) continue
        val left = layout.getHorizontalPosition(from, true)
        // In the middle of a line the marker stays inside the space between the words, or it would touch the letter next to it.
        val before = if (from == layout.getLineStart(line)) air else 3.dp.toPx()
        val after = if (to >= layout.getLineEnd(line, visibleEnd = true)) air else 3.dp.toPx()
        val right = if (to >= layout.getLineEnd(line, visibleEnd = true)) layout.getLineRight(line) else layout.getHorizontalPosition(to, true)
        val middle = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2
        val height = (layout.getLineBottom(line) - layout.getLineTop(line)) - 2.dp.toPx()
        drawRoundRect(
            yellow, Offset(minOf(left, right) - before, middle - height / 2), Size(kotlin.math.abs(right - left) + before + after, height),
            CornerRadius(6.dp.toPx()),
        )
    }
}

/** The first things to do, in order. Short enough to read out to somebody over the phone. */
@Composable
internal fun WhatToDo(steps: List<String>) {
    if (steps.isEmpty()) return
    Section("What to do now", card = true)
    Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(horizontal = 20.dp, vertical = 18.dp), Arrangement.spacedBy(16.dp)) {
        steps.forEachIndexed { i, step ->
            Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Box(Modifier.sizeIn(36.dp, 36.dp).background(SafetyColor.Green, CircleShape), Alignment.Center) { Text("${i + 1}", style = SafetyType.titleMedium, color = SafetyColor.Forest) }
                WholeWords(step.keepNumbersWhole(), SafetyType.titleMedium, SafetyColor.Ink, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReasonCard(reasons: List<Reason>) = OutlineCard {
    reasons.forEachIndexed { i, reason ->
        if (i > 0) Divider(picture = true)
        InfoRow(reason.icon, reason.title, reason.body)
    }
}

/** An app cannot block someone inside another app, so say how and open it. */
@Composable
fun BlockSheetContent(alert: Alert, onOpenApp: () -> Unit, onDone: () -> Unit) {
    val app = ChatApps.of(alert.app)
    val label = app?.name ?: ChatApps.displayName(alert.app, androidx.compose.ui.platform.LocalContext.current)
    Text(app?.howToBlock ?: "Open the app and use its menu to block or report the sender.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(12.dp))
    Text("Take a screenshot first if you may want to report it.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(24.dp))
    SafetyButton("Open $label", Modifier.fillMaxWidth(), onClick = onOpenApp)
    Spacer(Modifier.height(12.dp))
    SafetyButton("I’ve blocked them", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onDone)
}
