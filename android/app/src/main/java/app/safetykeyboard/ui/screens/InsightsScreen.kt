package app.safetykeyboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.safetykeyboard.R
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.insights.Insights
import app.safetykeyboard.insights.PersonInsight
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.art.AdviceIcon
import app.safetykeyboard.ui.components.Avatar
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.FoldRow
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.theme.LocalLargerText
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyType
import app.safetykeyboard.ui.theme.rememberEntrance
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where the paragraph at the top comes from. */
enum class Writer(val says: String) {
    Notes("Counted on this phone"), Busy("The AI on this phone is writing…"), Ai("Written by the AI on this phone")
}

/**
 * For guardians: what the alerts show when they are put side by side. [paragraph] is what the AI made of the notes, if it did.
 * The page shows numbers, and every one of them opens to say more. Apart from the icons there is a picture only while there are none.
 */
@Composable
fun InsightsScreen(insights: Insights, paragraph: String?, writer: Writer, onBack: () -> Unit, onModel: (() -> Unit)? = null) =
    DetailPage("Family insights", onBack) {
        ThisWeek(insights)
        if (insights.total == 0) Picture(R.drawable.art_board, 208.dp, Modifier.padding(top = 24.dp))
        Spacer(Modifier.height(12.dp))
        RowCard(rows = buildList {
            add {
                FoldRow("In a few words", writer.says, leading = { SpotIcon(Spot.Words, size = 44.dp) }) {
                    Text(paragraph ?: insights.notes.joinToString(" "), style = SafetyType.bodyLarge, color = SafetyColor.Ink)
                }
            }
            if (onModel != null && insights.thisWeek > 0) add { LinkRow("Get the AI summary", "Works on this phone", leading = { SpotIcon(Spot.Download, size = 44.dp) }, onClick = onModel) }
        })
        if (insights.advice.isNotEmpty()) {
            Section("What could help", card = true)
            RowCard(rows = insights.advice.map { tip ->
                {
                    FoldRow(tip.title, "Tap for how", leading = { AdviceIcon(icon(tip.kind)) }) { Text(tip.text, style = SafetyType.bodyLarge, color = SafetyColor.Ink) }
                }
            })
        }
        if (insights.total > 0) {
            Section("Week by week", card = true)
            Chart {
                Columns(insights.weeks.map { week -> Pillar(if (week === insights.weeks.last()) "Now" else short(week.last.minusDays(6)), week.count, week === insights.weeks.last()) }) { i ->
                    if (i == insights.weeks.lastIndex) "This week" else "Week from ${long(insights.weeks[i].last.minusDays(6))}"
                }
            }
            Spacer(Modifier.height(12.dp))
            RowCard(rows = buildList {
                add {
                    FoldRow("Kinds of risk", "Mostly ${name(insights.kinds.first().first).lowercase()}", leading = { SpotIcon(Spot.Counts, size = 44.dp) }) {
                        Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(18.dp)) {
                            insights.kinds.forEachIndexed { i, (kind, count) -> Line(name(kind), count, count.toFloat() / insights.kinds.first().second, i, i == 0) }
                        }
                    }
                }
                // With fewer, a pattern would only be chance.
                if (insights.total >= ENOUGH) add {
                    val most = insights.times.values.max()
                    FoldRow("Time of day", "Mostly ${insights.times.entries.first { it.value == most }.key.say}", leading = { SpotIcon(Spot.Clock, size = 44.dp) }) {
                        Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(18.dp)) {
                            insights.times.entries.forEachIndexed { i, (part, count) -> Line(part.title, count, count.toFloat() / most, i, count == most, part.hours) }
                        }
                    }
                }
            })
        }
        if (insights.people.isNotEmpty()) {
            Section("Person by person", card = true)
            RowCard(rows = insights.people.map { person ->
                {
                    FoldRow(person.member.name, person.short, leading = { Avatar(person.member.name, person.member.id) }) { Text(describe(person), style = SafetyType.bodyLarge, color = SafetyColor.Ink) }
                }
            })
        }
        Spacer(Modifier.height(20.dp))
        RowCard(rows = listOf {
            FoldRow("About this page", "We can miss things") {
                Text("No alert doesn’t mean that all is well.\n\nThis page is worked out on your phone, from alerts that you had already. Nobody’s messages are in it.", style = SafetyType.bodyLarge, color = SafetyColor.Ink)
            }
        })
    }

private const val ENOUGH = 4

/** Two numbers to compare, and what they mean. */
@Composable
private fun ThisWeek(insights: Insights) = Column(Modifier.fillMaxWidth().background(SafetyColor.Hero, SafetyShape.Hero).padding(22.dp).semantics(mergeDescendants = true) {}) {
    DisplayText(insights.headline, style = SafetyType.headlineMedium, color = SafetyColor.Green)
    // With large text, a number that has no room left goes below the others.
    FlowRow(Modifier.padding(top = 16.dp), Arrangement.spacedBy(28.dp), Arrangement.spacedBy(12.dp)) {
        Count(insights.thisWeek, "this week")
        if (insights.comparable) Count(insights.weekBefore, "last week")
        Count(insights.total, "in 4 weeks")
    }
}

@Composable
private fun Count(number: Int, of: String) = Column {
    DisplayText("$number", style = SafetyType.displayMedium, color = SafetyColor.White)
    Text(of, style = SafetyType.bodySmall, color = SafetyColor.White)
}

@Composable
private fun Chart(content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(20.dp)) { content() }

private class Pillar(val label: String, val count: Int, val strong: Boolean)

/** One for each week, so every one has room for its number. [spoken] is what it is called for somebody who hears the page. */
@Composable
private fun Columns(all: List<Pillar>, spoken: (Int) -> String) {
    val most = all.maxOf { it.count }.coerceAtLeast(1)
    // The labels stand side by side, and would run into each other if they grew all the way.
    val label = SafetyType.labelMedium.let { if (LocalLargerText.current) it.copy(fontSize = it.fontSize * .8f) else it }
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = all.indices.joinToString(". ") { "${spoken(it)}: ${all[it].count}" } },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom,
    ) {
        all.forEachIndexed { i, column ->
            val grown = rememberEntrance(80 + 60 * i)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${column.count}", style = SafetyType.titleMedium, color = SafetyColor.Title)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height((TALLEST * column.count / most).coerceAtLeast(4.dp)).graphicsLayer {
                        transformOrigin = TransformOrigin(.5f, 1f)
                        scaleY = grown.value
                    }.background(if (column.count == 0) SafetyColor.Line else if (column.strong) SafetyColor.Accent else SafetyColor.Bar, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    column.label, style = label, color = if (column.strong) SafetyColor.Title else SafetyColor.Grey, textAlign = TextAlign.Center,
                    fontWeight = if (column.strong) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true),
                )
            }
        }
    }
}

private val TALLEST = 96.dp

/** A bar that lies down, because the names of the kinds are long. */
@Composable
private fun Line(name: String, count: Int, share: Float, index: Int, strong: Boolean, more: String? = null) {
    val grown = rememberEntrance(80 + 60 * index)
    val track = SafetyColor.Line
    val bar = if (strong) SafetyColor.Accent else SafetyColor.Bar
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row {
            Column(Modifier.weight(1f)) {
                Text(name, style = SafetyType.bodyLarge, color = SafetyColor.Ink)
                if (more != null) Text(more, style = SafetyType.bodySmall, color = SafetyColor.Grey)
            }
            Spacer(Modifier.width(12.dp))
            Text("$count", style = SafetyType.titleMedium, color = SafetyColor.Title)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().height(10.dp).drawBehind {
                val round = CornerRadius(size.height / 2)
                drawRoundRect(track, cornerRadius = round)
                if (share > 0f) drawRoundRect(bar, size = Size((size.width * share * grown.value).coerceAtLeast(size.height), size.height), cornerRadius = round)
            },
        )
    }
}

private val PersonInsight.short: String get() = when {
    count > 0 -> "$count ${if (count == 1) "alert" else "alerts"}"
    member.shares -> "All quiet"
    else -> "Doesn’t share alerts"
}

/** An empty line would look like good news about somebody who shares nothing. */
private fun describe(person: PersonInsight): String {
    val alerts = when {
        person.count == 0 -> if (person.member.shares) "No alerts in four weeks" else null
        else -> "${person.count} ${if (person.count == 1) "alert" else "alerts"}, ${if (person.thisWeek == 0) "none" else person.thisWeek} this week" +
            if (person.count > 2 && person.most != null) ". Mostly ${name(person.most).lowercase()}" else ""
    }
    return listOfNotNull(alerts, if (person.member.shares) null else "Doesn’t share alerts, so we can’t tell").joinToString(". ")
}

private fun name(kind: RiskKind): String = when (kind) {
    RiskKind.SCAM -> "Scams"
    RiskKind.SECRECY -> "“Keep this secret”"
    RiskKind.THREAT -> "Threats or bullying"
    RiskKind.DISTRESS -> "Cries for help"
    RiskKind.TEST -> "Tests"
}

private fun short(day: LocalDate) = day.format(DateTimeFormatter.ofPattern("d MMM", Locale.UK))
private fun long(day: LocalDate) = day.format(DateTimeFormatter.ofPattern("d MMMM", Locale.UK))
