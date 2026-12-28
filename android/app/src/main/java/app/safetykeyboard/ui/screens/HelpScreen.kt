package app.safetykeyboard.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.components.RowCard
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.ui.art.HelpScene
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.art.Spot
import app.safetykeyboard.ui.art.SpotIcon
import app.safetykeyboard.ui.components.CircleButton
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.PageTop
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.data.Audience
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.ScrollPage
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.TwoLines
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetySpace
import app.safetykeyboard.ui.theme.SafetyType

private class Line(val name: String, val about: String, val icon: Spot, val intent: () -> Intent)

/** Free UK numbers. Check them before every release: see docs/RELEASE.md. */
private val samaritans = Line("Samaritans", "Any age · 116 123", Spot.Call) { Advice.dial("116123") }
private val childline = Line("Childline", "Under 19 · 0800 1111", Spot.Call) { Advice.dial("08001111") }
private val shout = Line("Shout", "Text SHOUT to 85258", Spot.Chats) { Advice.text("85258", "SHOUT") }
private val silverLine = Line("The Silver Line", "Older people · 0800 4 70 80 90", Spot.Call) { Advice.dial("08004708090") }
private val bank = Line("Your bank", "Shared money details? Call 159", Spot.Bank) { Advice.dial("159") }

/** Whoever told us their age need not look past the lines for others. */
private fun moreLines(whose: Audience) = when (whose) {
    Audience.YOUNG -> listOf(shout, samaritans, bank)
    Audience.ANYONE -> listOf(childline, shout, silverLine, bank)
    Audience.OLDER -> listOf(silverLine, bank, shout)
}

/** What people of that age are asked about most. */
private fun tips(whose: Audience) = when (whose) {
    Audience.YOUNG -> youngTips
    Audience.ANYONE -> tips
    Audience.OLDER -> olderTips
}

private val youngTips = listOf(
    Triple("Someone wants a photo", Spot.Lock, "You never have to send one. If you already did, it’s not your fault. Childline can help to get it taken down."),
    Triple("I should keep it secret", Spot.Key, "That’s a warning sign, even from someone nice. Tell an adult you trust. You’re not in trouble."),
    Triple("Someone is upsetting me", Spot.Support, "You don’t have to reply. Save the message, block the sender and tell someone you trust."),
    Triple("Easy money", Spot.Bank, "Never let anyone use your bank account, or carry a bag for them. It can be a crime, even if you didn’t know. Say no and tell someone at home."),
)

private val olderTips = listOf(
    Triple("My “bank” called me", Spot.Bank, "Hang up. Wait a few minutes, then dial 159. Your bank never asks you to move money or to share a code."),
    Triple("Someone is at the door", Spot.Shield, "You don’t have to open it. Don’t agree to any work or pay on the day. Ring someone you trust first."),
    Triple("They want into my computer", Spot.Device, "Say no and hang up. Real companies don’t ring about a virus. If you let them in, turn it off and call your bank."),
    Triple("Someone wants money", Spot.Parcel, "Call the person on a number you already know. If you’ve sent money, ring your bank straight away."),
)

private val tips = listOf(
    Triple("Someone wants money", Spot.Bank, "Pause before paying. Call the person on a number you already know. If you’ve sent money, contact your bank straight away."),
    Triple("An email looks suspicious", Spot.Mail, "Leave links and attachments alone. Open the company’s app yourself. To check the wording, select it and choose Check this message or Share."),
    Triple("Someone is upsetting me", Spot.Support, "You don’t have to reply. Save the message if it’s safe, block the sender and tell someone you trust."),
)

/** 09 */
@Composable
fun HelpScreen(onCheck: () -> Unit = {}, whose: Audience = Audience.ANYONE, onOpen: (Intent) -> Unit) = ScrollPage(top = 12.dp, bottom = SafetySpace.tabBarClearance) {
    val first = Advice.lifeline(whose)
    PageTop("You’re not alone", "Unkind or upsetting messages are not your fault.")
    // The sofa stands on the card, with no gap.
    HelpScene(Modifier.fillMaxWidth().height(154.dp))
    Column(Modifier.fillMaxWidth().background(SafetyColor.Hero, SafetyShape.Hero).padding(20.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text("${first.name} · ${first.terms}", style = SafetyType.bodyLarge, color = SafetyColor.White)
            DisplayText(first.number, style = SafetyType.displayMedium, color = SafetyColor.Green)
        }
        Spacer(Modifier.height(12.dp))
        SafetyButton("Call ${first.name}", Modifier.fillMaxWidth(), icon = SafetyIcons.Phone) { onOpen(first.dial()) }
    }
    Spacer(Modifier.height(12.dp))
    Row(
        Modifier.fillMaxWidth().background(SafetyColor.Warn, SafetyShape.Card).padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TwoLines("In danger right now?", "Call 999.", Modifier.weight(1f), helpColour = SafetyColor.Ink)
        CircleButton(SafetyIcons.Phone, "Call 999", fill = SafetyColor.Green, size = 52.dp) { onOpen(Advice.dial("999")) }
    }
    Section("What happened?", card = true)
    var open by rememberSaveable { mutableStateOf(-1) }
    val still = LocalReducedMotion.current
    RowCard(rows = buildList {
        add {
            LinkRow("Check a message", "Email, letter, screenshot", leading = { SpotIcon(Spot.Chats, delayMs = 60) }, onClick = onCheck)
        }
        tips(whose).forEachIndexed { index, tip ->
            add {
                Column {
                    LinkRow(tip.first, if (open == index) "Hide advice" else "Show advice",
                        leading = { SpotIcon(tip.second, delayMs = 80 + index * 40) }) {
                        open = if (open == index) -1 else index
                    }
                    val advice = @Composable {
                        Text(tip.third, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = SafetyType.bodyLarge, color = SafetyColor.Ink)
                    }
                    if (still) {
                        if (open == index) advice()
                    } else AnimatedVisibility(visible = open == index) { advice() }
                }
            }
        }
    })
    Section("More people who listen")
    Rows(moreLines(whose)) { line -> LinkRow(line.name, line.about.keepNumbersWhole(), leading = { SpotIcon(line.icon, size = 44.dp) }) { onOpen(line.intent()) } }
}
