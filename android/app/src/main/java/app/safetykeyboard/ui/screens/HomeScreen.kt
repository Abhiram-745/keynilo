package app.safetykeyboard.ui.screens

import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.components.CircleButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.Family
import app.safetykeyboard.ui.art.Actor
import app.safetykeyboard.ui.components.roomForTwo
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.components.Avatar
import app.safetykeyboard.data.Person
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import app.safetykeyboard.model.PhoneModel
import app.safetykeyboard.ui.art.AdviceIcon
import androidx.compose.foundation.layout.heightIn
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.ProtectionLandscape
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.SkyLight
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.art.drained
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.IconChip
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RevealHeadline
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.counted
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.SectionTitle
import app.safetykeyboard.ui.components.pressable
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

/** What the big card says. It must never claim more than is really switched on. The [colour] drains from its picture too. */
enum class Protection(val lines: List<String>, val help: String, val colour: Float = 1f) {
    On(listOf("Protection", "is on"), "Checked on this phone"),
    Partly(listOf("Partly", "on"), "Tap to see what is off", colour = .45f),
    Off(listOf("Protection", "is off"), "Tap to switch it on", colour = 0f),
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
    /** Family mode was chosen while setting up, and there is no family yet. */
    val familyWaiting: Boolean = false,
    /** Messages are checked, but Android hides what we say about them. */
    val hushed: Boolean = false,
    /** This phone may still stop us when the app is closed. */
    val mayStop: Boolean = false,
    /** The island is off, and its page was never opened. */
    val offerIsland: Boolean = false,
    /** Websites are not checked, and the page about it was never opened. */
    val offerWeb: Boolean = false,
    /** Whoever this phone's owner turns to. */
    val people: List<Person> = emptyList(),
    val family: Family? = null,
    /** What a guardian was told, as far as this phone has it at hand. */
    val familyAlerts: List<FamilyAlert> = emptyList(),
) {
    /** What was done for this very person today, once there is something to tell. */
    val today: String? get() = week.lastOrNull()?.checked?.takeIf { protection == Protection.On && it > 0 }
        ?.let { if (it == 1) "1 message checked today" else "$it messages checked today" }
    val checking: Boolean get() = protection == Protection.On || protection == Protection.Partly
    val flagged: Int get() = alerts.count { now - it.time < 7 * 86_400_000L }
}

class HomeActions(
    val name: () -> Unit = {},
    val settings: () -> Unit = {},
    val alerts: () -> Unit = {},
    val protection: () -> Unit = {},
    val ask: () -> Unit = {},
    val addPerson: () -> Unit = {},
    val call: (Person) -> Unit = {},
    val askOne: (Person) -> Unit = {},
    val finishFamily: () -> Unit = {},
    val family: () -> Unit = {},
    val invite: () -> Unit = {},
    val help: () -> Unit = {},
    val model: () -> Unit = {},
    val alert: (Alert) -> Unit = {},
    val keep: () -> Unit = {},
    val warnings: () -> Unit = {},
    val island: () -> Unit = {},
    val web: () -> Unit = {},
    val check: () -> Unit = {},
    /** For a guardian: how one person in the family is. */
    val member: (Member) -> Unit = {},
)

@Composable
fun HomeScreen(data: HomeData, actions: HomeActions) = ScrollPage(top = 8.dp, bottom = SafetySpace.tabBarClearance) {
    val guarded = data.family?.takeIf { it.guarding }
    Greeting(data.name, actions)
    ProtectionCard(data.protection, data.today ?: data.protection.help, actions.protection)
    Spacer(Modifier.height(12.dp))
    if (guarded != null) {
        FamilyCard(guarded, data.familyAlerts, data.now, actions)
        Spacer(Modifier.height(12.dp))
    }
    if (guarded == null || data.people.isNotEmpty()) TrustedCard(data.people, actions)
    NextThing(data, actions)
    Section(data.alertsTitle, card = data.alerts.isEmpty(), link = if (data.alerts.isEmpty()) null else "See all", onLink = actions.alerts)
    if (data.alerts.isEmpty()) NothingYet() else Rows(data.alerts.take(3), Alert::id) { AlertRow(it, data.now) { actions.alert(it) } }
}

private val HomeData.alertsTitle get() = if (unseen && alerts.isNotEmpty()) "New alert" else "Recent alerts"

/**
 * For somebody who is looked out for: one page and no tabs. It says whether all is well, who to call, and where help is.
 * Whatever else the app can do is behind the button at the top, and most of that is one step further away.
 */
@Composable
fun SimpleHomeScreen(data: HomeData, actions: HomeActions) = ScrollPage(top = 8.dp, bottom = 32.dp) {
    Greeting(data.name, actions)
    ProtectionCard(data.protection, data.today ?: data.protection.help, actions.protection)
    Spacer(Modifier.height(12.dp))
    val first = data.people.firstOrNull()
    val guardian = data.family?.guardians?.firstOrNull { it.id != data.family.me }?.name
    Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Something feels off?")
        if (first == null) {
            Text(if (guardian == null) "Add someone you can call." else "Add $guardian’s number, and calling is one tap.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
            SafetyButton(if (guardian == null) "Add someone" else "Add $guardian’s number", Modifier.fillMaxWidth(), icon = SafetyIcons.Plus, onClick = actions.addPerson)
        } else {
            val name = first.name.trim().substringBefore(' ')
            SafetyButton("Call $name", Modifier.fillMaxWidth(), icon = SafetyIcons.Phone) { actions.call(first) }
            SafetyButton("Ask $name to call me", Modifier.fillMaxWidth(), ButtonKind.Outline, SafetyIcons.Chat) { actions.askOne(first) }
            if (data.people.size > 1) Box(Modifier.fillMaxWidth(), Alignment.Center) { TextLink("Someone else", onClick = actions.ask) }
        }
    }
    NextThing(data, actions)
    Spacer(Modifier.height(12.dp))
    RowCard(rows = buildList {
        add {
            LinkRow(
                if (data.unseen && data.alerts.isNotEmpty()) "New alert" else "Alerts", when (data.alerts.size) {
                    0 -> "Nothing risky so far"
                    1 -> "1 message looked risky"
                    else -> "${data.alerts.size} messages looked risky"
                }, leading = { SpotIcon(Spot.Bell, delayMs = if (data.unseen) 180 else null) }, onClick = actions.alerts,
            )
        }
        add { LinkRow("Check a message", "Is it a scam?", leading = { SpotIcon(Spot.Chats) }, onClick = actions.check) }
        add { LinkRow("Get help", "Someone to talk to", leading = { SpotIcon(Spot.Support) }, onClick = actions.help) }
        if (data.family != null) add {
            LinkRow(data.family.name, if (data.family.guarding) "You’re a guardian" else if (data.family.sharing) "Told about risky messages" else "They aren’t told anything", leading = { SpotIcon(Spot.People) }, onClick = actions.family)
        }
    })
}

@Composable
private fun Greeting(name: String, actions: HomeActions) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).pressable(CircleShape, label = "Change your name", onClick = actions.name),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp).background(SafetyColor.Green, CircleShape), Alignment.Center) {
                val initial = name.firstOrNull()?.uppercase()
                if (initial == null) Icon(SafetyIcons.Person, null, Modifier.size(24.dp), SafetyColor.Forest)
                else DisplayText(initial, style = SafetyType.titleLarge, color = SafetyColor.Forest)
            }
            DisplayText("Hi ${name.ifEmpty { "there" }}", style = SafetyType.titleLarge, color = SafetyColor.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        CircleButton(SafetyIcons.Sliders, "Settings", onClick = actions.settings)
    }
    Spacer(Modifier.height(18.dp))
}

/** What is still to do, one thing at a time and the most important one first. */
@Composable
private fun NextThing(data: HomeData, actions: HomeActions) {
    val row: @Composable () -> Unit = when {
        data.hushed -> ({ LinkRow("Let warnings show", "Your phone hides them", leading = { SpotIcon(Spot.Bell) }, onClick = actions.warnings) })
        data.familyWaiting -> ({ LinkRow("Finish your family", "Invite them, or join them", leading = { SpotIcon(Spot.People) }, onClick = actions.finishFamily) })
        data.mayStop -> ({ LinkRow("Keep it running", "So checks don’t stop", leading = { SpotIcon(Spot.Clock) }, onClick = actions.keep) })
        // The big card says what comes first, and a download that nobody asked for yet can wait until then.
        !data.checking && !data.model.busy -> return
        data.model !is ModelState.Unsupported && data.model !is ModelState.Ready -> ({ ModelRow(data.model, data.offline, data.checking, actions.model) })
        data.offerWeb -> ({ LinkRow("Stop scam websites", "And fake pop-ups", leading = { SpotIcon(Spot.Pause) }, onClick = actions.web) })
        data.offerIsland -> ({ LinkRow("Warnings in any app", "Turn on the island", leading = { SpotIcon(Spot.Bell) }, onClick = actions.island) })
        else -> return
    }
    Spacer(Modifier.height(12.dp))
    RowCard(rows = listOf(row))
}

/** For a guardian: how everybody is, without having to look for it. */
@Composable
private fun FamilyCard(family: Family, alerts: List<FamilyAlert>, now: Long, actions: HomeActions) {
    val others = family.members.filter { it.id != family.me }.sortedBy { it.role == Role.GUARDIAN }
    RowCard(rows = buildList {
        if (others.isEmpty()) add { LinkRow("Invite your family", "Show them a code, or send a link", leading = { SpotIcon(Spot.People) }, onClick = actions.invite) }
        for (member in others.take(3)) add { LinkRow(member.name, howIs(member, family, alerts, now), leading = { Avatar(member.name, member.id) }) { actions.member(member) } }
        add { LinkRow(family.name, if (others.size > 3) "See all ${family.members.size} people" else "Alerts and invitations", leading = { SpotIcon(Spot.Bell) }, onClick = actions.family) }
    })
}

@Composable
private fun ProtectionCard(protection: Protection, help: String, onClick: () -> Unit) {
    val wide = LocalLargerText.current
    val on = protection == Protection.On
    val dark = LocalPalette.current.dark
    val title = if (dark) Color(0xFFC3FA9F) else SafetyColor.Forest
    val body = if (dark) SafetyColor.White else Color(0xFF103629)
    val still = LocalReducedMotion.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val colour by animateFloatAsState(protection.colour, if (still) snap() else tween(600), label = "colour")
    val depth by animateFloatAsState(if (pressed && !still) 1f else 0f, SafetyMotion.toggle(), label = "valley depth")
    val alive = protection.colour == 1f
    Box(
        Modifier.pressable(SafetyShape.Hero, source = source, label = if (on) "Review protection settings" else null, onClick = onClick)
            .fillMaxWidth().clip(SafetyShape.Hero).semantics(mergeDescendants = true) {},
    ) {
        ProtectionLandscape(Modifier.matchParentSize().drained { colour }, alive = alive) { depth }
        Column(Modifier.fillMaxWidth().heightIn(min = 208.dp).padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 26.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RevealHeadline(protection.lines, SafetyType.headlineLarge, color = title, reveal = false)
                    if (!wide) Text(help, Modifier.padding(top = 8.dp), style = SafetyType.bodySmall, color = body)
                }
                Box(Modifier.size(if (wide) 86.dp else 114.dp), Alignment.Center) {
                    SkyLight(dark, Modifier.matchParentSize().drained { colour }, alive = alive) { depth }
                }
            }
            if (wide) Text(help, Modifier.fillMaxWidth(.72f).padding(top = 8.dp), style = SafetyType.bodyLarge, color = body)
        }
    }
}

/** The one thing to do from here: turn to a real person, by name. Everything else is checked without being asked. */
@Composable
private fun TrustedCard(people: List<Person>, actions: HomeActions) {
    if (people.isEmpty()) {
        RowCard(rows = listOf { LinkRow("Who do you turn to?", "Add someone you trust", leading = { SpotIcon(Spot.People) }, onClick = actions.addPerson) })
        return
    }
    val names = people.map { it.name.trim().substringBefore(' ') }
    val one = people.size == 1
    val near = when (people.size) {
        1 -> "${names[0]} is"
        2 -> "${names[0]} and ${names[1]} are"
        else -> "${names[0]}, ${names[1]} and others are"
    }
    Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (roomForTwo()) Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                for (person in people.take(2)) Box(Modifier.background(SafetyColor.Card, SafetyShape.Avatar).padding(2.dp)) { Avatar(person.name, person.id) }
            }
            TwoLines("Something feels off?", "$near one text away", Modifier.weight(1f))
        }
        SafetyButton(if (one) "Ask ${names[0]}" else "Ask someone I trust", Modifier.fillMaxWidth(), onClick = actions.ask)
    }
}

/** For the page with all alerts. An empty chart says nothing to someone who has only just begun. */
@Composable
internal fun WeekCard(week: List<StatsStore.Day>, flagged: Int) {
    val total = week.sumOf { it.checked }
    Column(Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("This week", Modifier.weight(1f).alignByBaseline())
            DisplayText("${counted(total)}", Modifier.alignByBaseline(), style = SafetyType.headlineMedium, color = SafetyColor.Title)
        }
        Text(
            "Messages checked per\u00A0day" + if (flagged > 0) ". $flagged\u00A0looked\u00A0risky" else "",
            style = SafetyType.bodySmall, color = SafetyColor.Grey,
        )
        Spacer(Modifier.height(12.dp))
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
    // The type scale stops the axis labels from growing wider than their bar.
    val style = SafetyType.labelMedium.let { if (LocalLargerText.current) it.copy(fontSize = it.fontSize * .78f, letterSpacing = it.letterSpacing) else it }

    /** Stays over the middle of its bar, even where it is wider than that. */
    @Composable
    fun Label(text: String) = Text(
        text, Modifier.wrapContentWidth(unbounded = true), style = style, color = if (today) SafetyColor.Title else SafetyColor.Grey,
        fontWeight = if (today) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false,
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Label("${day.checked}")
        Spacer(Modifier.height(4.dp))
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
private fun ModelRow(state: ModelState, offline: Boolean, checking: Boolean, onClick: () -> Unit) {
    val meanwhile = if (checking) ". Built-in rules are checking until then" else ""
    val total = PhoneModel.of(LocalContext.current).bytes
    val (title, help) = when (state) {
        is ModelState.Downloading -> "Getting the smarter AI checker" to "${state.percent(total)}% done$meanwhile"
        is ModelState.Waiting -> "AI checker waiting" to
            (if (offline) "You’re offline. " else "") + if (state.wifiOnly) "It will carry on when you’re on Wi‑Fi" else "It will carry on when you’re online"
        is ModelState.Verifying -> "Checking the download" to "Nearly done"
        is ModelState.Paused -> "AI checker paused" to "${state.percent(total)}% done. Tap to carry on"
        is ModelState.Failed -> "The download stopped" to "Built-in rules are still checking. Tap to try again"
        else -> "Add the smarter AI checker" to if (offline) "Built-in rules are checking. You can add it when you’re online" else "Built-in rules are checking for now"
    }
    LinkRow(title, help, leading = { DownloadChip(if (state is ModelState.Verifying) 1f else state.percent(total) / 100f) }, onClick = onClick)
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
fun NothingYet(title: String = "All quiet", text: String = "If a message looks risky, you’ll find it here.", picture: Actor = Actor.Quiet) {
    Column(
        Modifier.fillMaxWidth().background(SafetyColor.Card, SafetyShape.Card).padding(horizontal = 24.dp, vertical = 28.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Picture(picture, 132.dp)
        Spacer(Modifier.height(16.dp))
        DisplayText(title, style = SafetyType.titleLarge, color = SafetyColor.Title)
        Spacer(Modifier.height(4.dp))
        Text(text, style = SafetyType.bodyLarge, color = SafetyColor.Grey, textAlign = TextAlign.Center)
    }
}
