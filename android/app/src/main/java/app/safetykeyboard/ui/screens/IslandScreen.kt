package app.safetykeyboard.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.safetykeyboard.R
import app.safetykeyboard.advice.open
import app.safetykeyboard.data.Settings
import app.safetykeyboard.graph
import app.safetykeyboard.island.Camera
import app.safetykeyboard.island.Face
import app.safetykeyboard.island.IslandActions
import app.safetykeyboard.island.IslandBody
import app.safetykeyboard.island.Kind
import app.safetykeyboard.island.Island
import app.safetykeyboard.island.Place
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.theme.LocalPalette
import app.safetykeyboard.ui.theme.LocalReducedMotion
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyShape
import app.safetykeyboard.ui.theme.SafetyTheme
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.delay

class IslandPageActions(
    val back: () -> Unit = {},
    val island: (Boolean) -> Unit = {},
    val everyCheck: (Boolean) -> Unit = {},
    val everyApp: (Boolean) -> Unit = {},
    val allow: () -> Unit = {},
    val notifications: () -> Unit = {},
    val example: () -> Unit = {},
)

/** [allowed] is Android's own switch for it, and [listening] whether messages are being checked at all. */
@Composable
fun IslandScreen(choices: Settings.Snapshot, allowed: Boolean, listening: Boolean, actions: IslandPageActions) =
    DetailPage("Island", actions.back, "A small helper at the top of your screen. It shows when a message is being checked, and speaks up if one looks off.") {
        val on = choices.island && allowed
        IslandPreview()
        Spacer(Modifier.height(20.dp))
        RowCard(rows = buildList {
            add { SwitchRow("Show the island", "Over any app you’re using", on, onChange = actions.island) }
            if (on) add { SwitchRow("Show every check", "A quick tick when a message looks fine", choices.islandChecks, onChange = actions.everyCheck) }
            if (choices.checkAllMessages) add { SwitchRow("Check every app", "Alerts from any app, not only chats and email", choices.checkEverything, onChange = actions.everyApp) }
        })
        if (choices.island && !allowed) {
            Spacer(Modifier.height(20.dp))
            Text("One more switch, in Android. Find Safety Keyboard in the list and turn on “Allow display over other apps”.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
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

        Section("Good to know")
        InfoRow(SafetyIcons.Lock, "It stays on this phone", "Everything is checked here. The island never shows the message or who sent it.")
        InfoRow(SafetyIcons.Bell, "It sees notifications", "Not chats that are open or muted, and not messages that an app hides.")
        InfoRow(SafetyIcons.Clock, "It may wait a few seconds", "Android’s own banner comes first. The island opens once that has gone.")
        InfoRow(SafetyIcons.DeviceCheck, "Some screens stay clear", "Android hides it on the lock screen, and banks may hide it in their apps.")
    }

/** The top of a phone, where the island plays its part over and over. */
@Composable
fun IslandPreview() {
    val still = LocalReducedMotion.current
    var face by remember { mutableStateOf<Face>(if (still) Face.Speaking(Island.EXAMPLE) else Face.Hidden) }
    if (!still) LaunchedEffect(Unit) {
        while (true) {
            for ((next, ms) in listOf(
                Face.Hidden to 900L, Face.Checking(Kind.Chat) to 1_500L, Face.Fine(Kind.Chat) to 1_400L, Face.Hidden to 1_200L,
                Face.Checking(Kind.Mail) to 1_400L, Face.Noticed(Island.EXAMPLE) to 900L, Face.Speaking(Island.EXAMPLE) to 4_200L, Face.Waiting(Island.EXAMPLE) to 1_800L,
            )) {
                face = next
                delay(ms)
            }
        }
    }
    val dark = LocalPalette.current.dark
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(248.dp).clip(SafetyShape.Hero).clearAndSetSemantics { contentDescription = "The island opens at the top of a phone and says: Take a moment" },
        Alignment.TopCenter,
    ) {
        Image(painterResource(if (dark) R.drawable.art_lake else R.drawable.art_meadow), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        val place = Place(maxWidth, 44.dp, Camera(24.dp, 14.dp))
        // A picture of a phone: its words do not grow with the text size of the real one.
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
            Row(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(face !is Face.Speaking, enter = fadeIn(), exit = fadeOut()) {   // the open island covers it
                    Text("9:41", style = SafetyType.titleSmall, color = if (dark) SafetyColor.White else SafetyColor.Forest)
                }
            }
            Box(Modifier.padding(top = 17.dp).size(14.dp).background(Color.Black, CircleShape))
            SafetyTheme(dark = true) { IslandBody(face, place, IslandActions()) }
        }
    }
}

/** Android does not tell when this changes, so look again twice a second while the page is open. */
@Composable
fun rememberIslandAllowed(): Boolean {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val island = context.graph.island
    val allowed by produceState(island.allowed, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = island.allowed
                delay(500)
            }
        }
    }
    return allowed
}

/** Our own page in Android 10. Later versions open the list of apps. */
fun Context.askToDrawOverApps(): Boolean =
    open(Intent(ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())) || open(Intent(ACTION_MANAGE_OVERLAY_PERMISSION))
