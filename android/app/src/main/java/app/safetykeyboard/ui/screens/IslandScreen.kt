package app.safetykeyboard.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.safetykeyboard.R
import app.safetykeyboard.data.Settings
import app.safetykeyboard.graph
import app.safetykeyboard.island.Fit
import app.safetykeyboard.island.Hole
import app.safetykeyboard.island.Face
import app.safetykeyboard.island.IslandActions
import app.safetykeyboard.island.IslandBody
import app.safetykeyboard.island.Kind
import app.safetykeyboard.island.Island
import app.safetykeyboard.island.PhoneIsland
import app.safetykeyboard.island.Place
import app.safetykeyboard.ui.art.Alive
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.Mood
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.BackButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.CircleButton
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.RevealHeadline
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.components.TextLink
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class IslandPageActions(
    val back: () -> Unit = {},
    val island: (Boolean) -> Unit = {},
    val rests: (Boolean) -> Unit = {},
    val nudge: (Settings.Nudge) -> Unit = {},
    val everyCheck: (Boolean) -> Unit = {},
    val everyApp: (Boolean) -> Unit = {},
    val allow: () -> Unit = {},
    val ofPhone: (Boolean) -> Unit = {},
    val letIn: () -> Unit = {},
    val notifications: () -> Unit = {},
    val example: () -> Unit = {},
)

/** [allowed] is Android's own switch for it, [own] the island that the phone has itself, and [listening] whether messages are being checked at all. */
@Composable
fun IslandScreen(choices: Settings.Snapshot, allowed: Boolean, listening: Boolean, actions: IslandPageActions, phone: Place = SAMPLE, own: PhoneIsland.State = PhoneIsland.State.None) =
    DetailPage("Island", actions.back, "A small helper at the top of your screen. It shows when a message is being checked, and speaks up if one looks off.") {
        val on = choices.island && allowed
        val ofPhone = choices.islandOfPhone && own == PhoneIsland.State.Open
        val rests = phone.canRest && own == PhoneIsland.State.None
        // The phone draws its own, so there is no telling what that looks like.
        if (ofPhone) Mascot(Modifier.align(Alignment.CenterHorizontally).height(150.dp), Mood.Careful) else IslandPreview(phone)
        Spacer(Modifier.height(20.dp))
        RowCard(rows = buildList {
            add { SwitchRow("Show the island", "Over any app you’re using", on, onChange = actions.island) }
            if (choices.island && own != PhoneIsland.State.None) add { SwitchRow("Use this phone’s island", "Only for warnings. Turn it off to see Keynilo’s own", choices.islandOfPhone, onChange = actions.ofPhone) }
            if (on && rests) add { SwitchRow("Keep it around the camera", "Also when there’s nothing to say", choices.islandRests, onChange = actions.rests) }
            if (on && !ofPhone) add { SwitchRow("Show every check", "A quick tick when a message looks fine", choices.islandChecks, onChange = actions.everyCheck) }
            if (choices.checkAllMessages) add { SwitchRow("Check every app", "Alerts from any app, not only chats and email", choices.checkEverything, onChange = actions.everyApp) }
        })
        if (choices.island && choices.islandOfPhone && own == PhoneIsland.State.Closed) {
            Spacer(Modifier.height(20.dp))
            Text("Your phone has to let Keynilo in. In its notification settings, turn on “Focus notifications” or “HyperIsland”. No such switch? Turn off “Use this phone’s island”, and Keynilo shows its own.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
            Spacer(Modifier.height(16.dp))
            SafetyButton("Open notification settings", Modifier.fillMaxWidth(), onClick = actions.letIn)
        } else if (choices.island && !allowed) {
            Spacer(Modifier.height(20.dp))
            Text("One more switch, in Android. Find Keynilo in the list and turn on “Allow display over other apps”.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
            Spacer(Modifier.height(16.dp))
            SafetyButton("Open Android’s switch", Modifier.fillMaxWidth(), onClick = actions.allow)
        } else if (on && !listening) {
            Spacer(Modifier.height(20.dp))
            Text("The island has nothing to show yet, because notifications aren’t being checked.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
            Spacer(Modifier.height(16.dp))
            SafetyButton("Check notifications", Modifier.fillMaxWidth(), onClick = actions.notifications)
        } else if (on) {
            Spacer(Modifier.height(20.dp))
            SafetyButton("Try it", Modifier.fillMaxWidth(), onClick = actions.example)
        }

        if (on && rests && choices.islandRests) LineUp(choices.islandNudge, actions.nudge)

        Section("Good to know")
        InfoRow(SafetyIcons.Lock, "It stays on this phone", "Everything is checked here. The island never shows the message or who sent it.")
        InfoRow(SafetyIcons.Bell, "It sees notifications", "Not chats that are open or muted, and not messages that an app hides.")
        InfoRow(SafetyIcons.Clock, "It may wait a few seconds", "Android’s own banner comes first. The island opens once that has gone.")
        InfoRow(SafetyIcons.DeviceCheck, "Some screens stay clear", "Android hides it on the lock screen, and banks may hide it in their apps.")
    }

/** The same as a step of setting up. [closed] when the phone has an island of its own, and does not let Keynilo in it yet. */
@Composable
fun IslandSetupScreen(on: Boolean, closed: Boolean, actions: IslandSetupActions, phone: Place = SAMPLE) = SetupPage(
    top = { BackButton(onClick = actions.back) },
    artHeight = 280.dp,
    art = { Box(it.padding(horizontal = 24.dp)) { IslandPreview(phone) } },
    buttonGap = 24.dp,
    buttons = {
        if (on) {
            SafetyButton("Carry on", Modifier.fillMaxWidth(), onClick = actions.leave)
            SafetyButton("Try it", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.example)
        } else {
            SafetyButton(if (closed) "Open notification settings" else "Turn on the island", Modifier.fillMaxWidth(), onClick = if (closed) actions.letIn else actions.turnOn)
            SafetyButton("Do this later", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.leave)
        }
    },
) {
    RevealHeadline(listOf(if (on) "The island is on" else "See it at a glance"), SafetyType.headlineLarge)
    Spacer(Modifier.height(12.dp))
    Text(
        when {
            on -> "It speaks up at the top of your screen when a message looks off. It never shows the message."
            closed -> "Your phone can show warnings in its own island. Turn on “Focus notifications” or “HyperIsland” for Keynilo."
            else -> "The island warns you at the top of your screen, in any app. Your phone asks for one switch: find Keynilo and turn on “Allow display over other apps”."
        },
        style = SafetyType.bodyLarge, color = SafetyColor.Grey,
    )
    if (closed && !on) {
        Spacer(Modifier.height(12.dp))
        TextLink("No such switch? Use Keynilo’s own", onClick = actions.useOurs)
    }
}

class IslandSetupActions(
    val back: () -> Unit = {},
    val turnOn: () -> Unit = {},
    val letIn: () -> Unit = {},
    val useOurs: () -> Unit = {},
    val example: () -> Unit = {},
    val leave: () -> Unit = {},
)

/** Some phones only say roughly where their camera is. The real island moves along with every tap. */
@Composable
private fun LineUp(nudge: Settings.Nudge, onNudge: (Settings.Nudge) -> Unit) {
    Section("Line it up")
    Text("If the island isn’t quite around your camera, nudge it until it is.", Modifier.padding(top = 4.dp), style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        for ((words, turn, to) in listOf(
            Triple("Left", 0f, nudge.copy(x = nudge.x - 1)), Triple("Up", 90f, nudge.copy(y = nudge.y - 1)),
            Triple("Down", -90f, nudge.copy(y = nudge.y + 1)), Triple("Right", 180f, nudge.copy(x = nudge.x + 1)),
        )) CircleButton(SafetyIcons.Back, words, Modifier.rotate(turn), size = 56.dp) { onNudge(to) }
    }
    Spacer(Modifier.height(12.dp))
    val sizes = @Composable { modifier: Modifier ->
        SafetyButton("Smaller", modifier, ButtonKind.Secondary, small = true) { onNudge(nudge.copy(size = nudge.size - 1)) }
        SafetyButton("Bigger", modifier, ButtonKind.Secondary, small = true) { onNudge(nudge.copy(size = nudge.size + 1)) }
    }
    if (LocalDensity.current.fontScale > 1.4f) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { sizes(Modifier.fillMaxWidth()) }
    else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) { sizes(Modifier.weight(1f)) }
    if (nudge != Settings.Nudge()) {
        Spacer(Modifier.height(4.dp))
        TextLink("Put it back") { onNudge(Settings.Nudge()) }
    }
}

/** A phone with its camera in the middle, for when the real one has none. */
private val SAMPLE = Place(390.dp, 48.dp, Hole(195.dp, 25.dp, 14.dp, 14.dp))

/** The top of a phone, where the island plays its part over and over. */
@Composable
fun IslandPreview(phone: Place = SAMPLE) {
    val still = LocalReducedMotion.current
    var face by remember { mutableStateOf<Face>(if (still) Face.Speaking(Island.EXAMPLE) else Face.Hidden) }
    if (!still) LaunchedEffect(Unit) {
        while (true) {
            for ((next, ms) in listOf(
                Face.Hidden to 500L, Face.Checking(Kind.Mail) to 1_300L, Face.Noticed(Island.EXAMPLE) to 700L, Face.Speaking(Island.EXAMPLE) to 4_200L,
                Face.Waiting(Island.EXAMPLE) to 1_600L, Face.Hidden to 700L, Face.Checking(Kind.Chat) to 1_300L, Face.Fine(Kind.Chat) to 1_200L,
            )) {
                face = next
                delay(ms)
            }
        }
    }
    val dark = LocalPalette.current.dark
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(280.dp).clip(SafetyShape.Hero).clearAndSetSemantics { contentDescription = "The island opens at the top of a phone and says: Take a moment" },
        Alignment.TopCenter,
    ) {
        Alive(if (dark) R.drawable.art_lake else R.drawable.art_meadow, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // This phone, with the camera where it really is. The picture is narrower than the screen, so everything on it is as much smaller.
        val real = if (phone.hole == null) SAMPLE else phone
        val hole = real.hole!!
        val scale = (maxWidth / min(real.width, 412.dp)).coerceAtMost(1f)
        val width = maxWidth / scale
        val side = if (real.fit == Fit.Corner) (if (real.left) hole.x else width - (real.width - hole.x)) else width / 2
        val place = real.copy(width = width, bar = max(real.bar, 40.dp), hole = hole.copy(x = side))
        // A picture of a phone: its words do not grow with the text size of the real one.
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * scale, 1f)) {
            Row(Modifier.fillMaxWidth().height(hole.y * 2).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(face !is Face.Speaking && !(place.fit == Fit.Corner && place.left), enter = fadeIn(), exit = fadeOut()) {   // the open island covers it
                    Text("9:41", style = SafetyType.titleSmall, color = if (dark) SafetyColor.White else SafetyColor.Forest)
                }
            }
            SafetyTheme(dark = true) { IslandBody(face, place, IslandActions(), rests = true, onScreen = true) }
            Lens(place)
        }
    }
}

/** The camera itself, so that everybody can see how the island goes around it. */
@Composable
internal fun Lens(place: Place) = Canvas(Modifier.fillMaxSize()) {
    val hole = place.hole ?: return@Canvas
    val middle = Offset(hole.x.toPx(), hole.y.toPx())
    val size = Size(hole.width.toPx(), hole.height.toPx())
    if (place.notch) return@Canvas
    drawRoundRect(Color(0xFF0B0D10), Offset(middle.x - size.width / 2, middle.y - size.height / 2), size, CornerRadius(size.height / 2))
    val r = size.height * .3f
    for (x in if (size.width > size.height * 1.4f) listOf(middle.x - size.width / 2 + size.height / 2, middle.x + size.width / 2 - size.height / 2) else listOf(middle.x)) {
        drawCircle(Color(0xFF1B2430), r, Offset(x, middle.y))
        drawCircle(Color(0xFF6E88A8), r * .28f, Offset(x - r * .35f, middle.y - r * .35f))
    }
}

/** Android does not tell when this changes, so look again twice a second while the page is open. */
@Composable
fun rememberIslandAllowed(): Pair<Boolean, PhoneIsland.State> {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val island = context.graph.island
    val allowed by produceState(island.allowed to island.phone.state, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = withContext(Dispatchers.IO) { island.phone.look().let { island.allowed to it } }
                if (now != value) island.wake()
                value = now
                delay(500)
            }
        }
    }
    return allowed
}

/** Our own page in Android 10. Later versions open the list of apps. */
fun Context.askToDrawOverApps(): Boolean =
    openOnTop(Intent(ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())) || openOnTop(Intent(ACTION_MANAGE_OVERLAY_PERMISSION))
