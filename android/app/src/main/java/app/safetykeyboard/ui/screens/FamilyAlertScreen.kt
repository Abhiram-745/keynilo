package app.safetykeyboard.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.advice.Help
import app.safetykeyboard.data.Person
import app.safetykeyboard.family.FamilyNotes
import app.safetykeyboard.family.Notice
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.components.BackButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RiskChip
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyType

class FamilyAlertActions(
    val back: () -> Unit = {},
    val call: (Person) -> Unit = {},
    val text: (Person) -> Unit = {},
    /** Nobody with this name is on the People page yet. */
    val add: () -> Unit = {},
    val help: (Help) -> Unit = {},
    val family: () -> Unit = {},
)

/**
 * Where a guardian's notification leads: one alert, and what to do about it. There is no message to show, because we never get it,
 * so the page is about the person. [who] is them on this phone's own list of people, if they are on it.
 */
@Composable
fun FamilyAlertScreen(notice: Notice, whenItWas: String, who: Person?, actions: FamilyAlertActions) = ScrollPage(top = 8.dp, bottom = 32.dp) {
    val about = GuardianAdvice.of(notice.kind, notice.name)
    BackButton(onClick = actions.back)
    Spacer(Modifier.height(20.dp))
    RiskChip(icon(notice.kind), about.chip)
    Spacer(Modifier.height(12.dp))
    DisplayText(FamilyNotes.about(notice.kind, notice.name), Modifier.semantics { heading() }, style = SafetyType.headlineLarge, color = SafetyColor.Title)
    Spacer(Modifier.height(8.dp))
    Text(whenItWas, style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    if (notice.kind == RiskKind.TEST) {
        Spacer(Modifier.height(16.dp))
        Text("It arrived, so real alerts will too. There’s nothing you need to do.", style = SafetyType.bodyLarge, color = SafetyColor.Ink)
        Spacer(Modifier.height(24.dp))
        SafetyButton("Done", Modifier.fillMaxWidth(), onClick = actions.back)
        return@ScrollPage
    }
    Spacer(Modifier.height(20.dp))
    if (who != null) {
        SafetyButton("Call ${who.name}", Modifier.fillMaxWidth(), icon = SafetyIcons.Phone) { actions.call(who) }
        Spacer(Modifier.height(12.dp))
        SafetyButton("Text ${who.name}", Modifier.fillMaxWidth(), ButtonKind.Secondary, SafetyIcons.Chat) { actions.text(who) }
    } else {
        SafetyButton("Add ${notice.name}’s number", Modifier.fillMaxWidth(), icon = SafetyIcons.Phone, onClick = actions.add)
        Spacer(Modifier.height(8.dp))
        Text("Then you can call from here next time. It stays on this phone.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
    }
    WhatToDo(about.steps)
    if (about.help.isNotEmpty()) {
        Section("Who can help")
        Rows(about.help, Help::text) { line -> LinkRow(line.text.keepNumbersWhole(), null, leading = { SpotIcon(Spot.Call, size = 44.dp) }) { actions.help(line) } }
    }
    Spacer(Modifier.height(20.dp))
    Text("We never see the message, so we can’t show it. We can be wrong too.", style = SafetyType.bodySmall, color = SafetyColor.Grey)
    Spacer(Modifier.height(20.dp))
    SafetyButton("See all family alerts", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.family)
}

/** What a guardian can do. It is about being there for somebody, and never about checking up on them. */
internal class GuardianAdvice private constructor(val chip: String, val steps: List<String>, val help: List<Help>, val text: String) {
    companion object {
        fun of(kind: RiskKind, name: String) = when (kind) {
            RiskKind.SCAM -> GuardianAdvice(
                "Possible scam",
                listOf("Give $name a ring. A text can wait.", "Ask if anybody wanted money, a code or a click.", "If they paid or shared a code, call their bank on 159 together."),
                listOf(Advice.bank), "Hi, did you get an odd message today? Don’t pay or send anything yet. Give me a ring and we’ll look at it together.",
            )
            RiskKind.SECRECY -> GuardianAdvice(
                "Asked to keep a secret",
                listOf("Find a quiet moment to talk to $name.", "Ask who has been in touch. Listen first, and don’t blame.", "Keep the messages, and block the sender together."),
                listOf(Advice.police), "Hi, how is your day? Give me a ring when you have a moment. You’re not in any trouble.",
            )
            RiskKind.THREAT -> GuardianAdvice(
                "Threat or bullying",
                listOf("Ask $name how they are, and listen.", "Tell them it’s not their fault, and they don’t have to reply.", "Take screenshots together. If someone is in danger, call 999."),
                listOf(Advice.police), "Hi, I’m thinking of you. Did somebody upset you today? Give me a ring when you can. It’s not your fault.",
            )
            RiskKind.DISTRESS -> GuardianAdvice(
                "Someone may need support",
                listOf("Ring $name now, or go and see them.", "Ask how things are. It may be about them, or about a friend.", "If you think somebody is in danger, call 999."),
                Advice.listeners, "Hi, I’m thinking of you. Can I give you a ring now?",
            )
            RiskKind.TEST -> GuardianAdvice("Test alert", emptyList(), emptyList(), "")
        }
    }
}

/**
 * The one person on the People page that a member's name can mean. Two of them, and we don't guess whom to call. A first name is
 * enough if that is all that one of the two has: "Sam" can be Sam Shah, but Sam Jones can't.
 */
internal fun List<Person>.named(name: String): Person? {
    fun first(words: String) = words.trim().substringBefore(' ')
    fun short(words: String) = ' ' !in words.trim()
    return singleOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) } ?: filter { first(it.name).equals(first(name), ignoreCase = true) }.singleOrNull()?.takeIf { short(it.name) || short(name) }
}
