package app.safetykeyboard.ui.screens

import app.safetykeyboard.ui.art.Actor
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.InfoRow
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.components.Section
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        status.steps.forEachIndexed { i, it -> StepCard(i, it.step, status.isDone(it), current = status.next == it) { onStep(it) } }
    }
    status.next?.let {
        Spacer(Modifier.height(20.dp))
        SafetyButton(it.step.button, Modifier.fillMaxWidth()) { onStep(it) }
    }
    Section("Good to know")
    InfoRow(SafetyIcons.Bell, "A quiet note stays in your list", "It shows that Keynilo is at work. You can hide it in your phone’s settings.")
    InfoRow(SafetyIcons.Clock, "It comes back by itself", "After your phone restarts, and after an update.")
    if (status.xiaomi) InfoRow(SafetyIcons.Lock, "Does it still stop?", "Open your recent apps, hold Keynilo and tap the padlock. Then your phone leaves it open.")
}
