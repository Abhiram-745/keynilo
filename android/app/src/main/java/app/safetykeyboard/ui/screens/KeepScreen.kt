package app.safetykeyboard.ui.screens

import app.safetykeyboard.ui.art.Actor
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.safetykeyboard.data.Settings
import app.safetykeyboard.keep.Phone
import app.safetykeyboard.ui.art.Picture
import app.safetykeyboard.ui.art.SafetyIcons
import app.safetykeyboard.ui.components.BackButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.RevealHeadline
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.Section
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyType
import kotlinx.coroutines.delay

/**
 * The phone's own switches that let us go on after the app is closed. [autostart] and [saver] only matter on a [xiaomi].
 * That phone does not always say how they stand. Then they count as done once the person has been there.
 */
data class KeepStatus(val unlimited: Boolean, val xiaomi: Boolean = false, val autostart: Boolean = true, val saver: Boolean = true) {
    val steps: List<Keeping> get() = if (xiaomi) Keeping.entries else listOf(Keeping.Unlimited)
    fun isDone(step: Keeping) = when (step) {
        Keeping.Unlimited -> unlimited
        Keeping.Autostart -> autostart
        Keeping.Saver -> saver
    }
    val next: Keeping? get() = steps.firstOrNull { !isDone(it) }

    companion object {
        fun read(context: Context, settings: Settings) = KeepStatus(
            Phone.unlimited(context), Phone.xiaomi, Phone.startsItself(context) ?: settings.sawAutostart, settings.sawBatterySaver,
        )
    }
}

enum class Keeping(internal val step: Step) {
    Unlimited(Step("Let it run in the background", "Tap Allow when your phone asks.", "Allow it")),
    Autostart(Step("Let it start by itself", "Find Keynilo in the list and switch it on.", "Open autostart")),
    Saver(Step("Turn off battery limits", "Choose “No restrictions”.", "Open battery saver")),
}

/** Android does not tell when these change, so look again twice a second while the page is open. */
@Composable
fun rememberKeepStatus(settings: Settings): KeepStatus {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val status by produceState(KeepStatus.read(context, settings), context, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = KeepStatus.read(context, settings)
                delay(500)
            }
        }
    }
    return status
}

@Composable
fun KeepScreen(status: KeepStatus, onBack: () -> Unit, onStep: (Keeping) -> Unit) = DetailPage(
    "Keep it running", onBack,
    if (status.next == null) "All done. Keynilo carries on when you close the app." else "Some phones stop apps to save power. ${if (status.steps.size == 1) "One switch lets" else "These switches let"} Keynilo carry on when you close it.",
) {
    Picture(Actor.Clock, 208.dp)
    Spacer(Modifier.height(24.dp))
    KeepSteps(status, onStep)
    status.next?.let {
        Spacer(Modifier.height(20.dp))
        SafetyButton(it.step.button, Modifier.fillMaxWidth()) { onStep(it) }
    }
    Section("Good to know")
    InfoRow(SafetyIcons.Bell, "A quiet note stays in your list", "It shows that Keynilo is at work. You can hide it in your phone’s settings.")
    InfoRow(SafetyIcons.Clock, "It comes back by itself", "After your phone restarts, and after an update.")
    if (status.xiaomi) InfoRow(SafetyIcons.Lock, "Does it still stop?", "Open your recent apps, hold Keynilo and tap the padlock. Then your phone leaves it open.")
}

/** The same as a step of setting up, where most people will see it for the only time. */
@Composable
fun KeepSetupScreen(status: KeepStatus, onBack: () -> Unit, onStep: (Keeping) -> Unit, onDone: () -> Unit) = SetupPage(
    top = { BackButton(onClick = onBack) },
    art = { room -> BoxWithConstraints(room.padding(vertical = 12.dp), Alignment.Center) { Picture(Actor.Clock, maxHeight.coerceAtMost(280.dp)) } },
    buttonGap = 24.dp,
    buttons = {
        val next = status.next
        if (next == null) SafetyButton("Carry on", Modifier.fillMaxWidth(), onClick = onDone)
        else {
            SafetyButton(next.step.button, Modifier.fillMaxWidth()) { onStep(next) }
            SafetyButton("Do this later", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = onDone)
        }
    },
) {
    RevealHeadline(listOf("Keep it running"), SafetyType.headlineLarge)
    Spacer(Modifier.height(8.dp))
    Text("Then Keynilo still checks your messages when you close it.", style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    Spacer(Modifier.height(16.dp))
    KeepSteps(status, onStep)
}

@Composable
private fun KeepSteps(status: KeepStatus, onStep: (Keeping) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    status.steps.forEachIndexed { i, it -> StepCard(i, it.step, status.isDone(it), current = status.next == it) { onStep(it) } }
}
