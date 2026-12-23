package app.safetykeyboard.ui.screens

import android.text.format.Formatter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.safetykeyboard.model.Failure
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.art.Mascot
import app.safetykeyboard.ui.art.Mood
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.BackButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyType

class ModelActions(
    val back: () -> Unit = {},
    val start: (mobileData: Boolean) -> Unit = {},
    val pause: () -> Unit = {},
    val delete: () -> Unit = {},
    val leave: () -> Unit = {},
)

/** The download. It is optional, and the screen says so: the rules are already checking. */
@Composable
fun ModelScreen(state: ModelState, total: Long, onWifi: Boolean, settingUp: Boolean, actions: ModelActions) {
    val context = LocalContext.current
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
    val done = when (state) {
        is ModelState.Waiting -> state.done
        is ModelState.Downloading -> state.done
        is ModelState.Paused -> state.done
        is ModelState.Failed -> state.done
        is ModelState.Verifying, ModelState.Ready -> total
        else -> 0L
    }
    val (title, text) = when (state) {
        is ModelState.Waiting -> "Waiting to start" to
            if (state.forWifi) "It will begin when you’re on Wi‑Fi. You can close this page." else "It will begin when you’re online. You can close this page."
        is ModelState.Downloading -> "${done * 100 / total}% done" to "${size(done)} of ${size(total)}. You can close this page and it will carry on."
        is ModelState.Verifying -> "Checking it" to "Making sure that every part arrived safely."
        is ModelState.Paused -> "Paused" to "${size(done)} of ${size(total)} is here. Carry on whenever you like."
        is ModelState.Failed -> "It stopped" to why(state.why, size(total - done))
        ModelState.Ready -> "It’s ready" to "The smarter checker is on this phone. It works with no internet."
        else -> "Add the smarter checker" to "A one-time download of ${size(total)}. " +
            if (onWifi) "Until it’s here, built-in rules check your messages." else "You’re on mobile data, so you may want to wait for Wi‑Fi. Built-in rules check your messages until then."
    }
    val later = if (settingUp) "Do this later" else "Not now"
    SetupPage(
        top = { BackButton(onClick = actions.back) },
        art = { modifier -> Box(modifier.padding(vertical = 24.dp), Alignment.Center) { ProgressMascot(state, done.toFloat() / total) } },
        buttons = {
            when (state) {
                is ModelState.Downloading, is ModelState.Waiting, is ModelState.Verifying -> {
                    SafetyButton(if (settingUp) "Carry on" else "Done", Modifier.fillMaxWidth(), onClick = actions.leave)
                    if (state is ModelState.Waiting && state.forWifi) {
                        SafetyButton("Use mobile data", Modifier.fillMaxWidth(), ButtonKind.Secondary) { actions.start(true) }
                    } else {
                        SafetyButton("Pause", Modifier.fillMaxWidth(), ButtonKind.Secondary, enabled = state !is ModelState.Verifying, onClick = actions.pause)
                    }
                }
                ModelState.Ready -> {
                    SafetyButton(if (settingUp) "Carry on" else "Done", Modifier.fillMaxWidth(), onClick = actions.leave)
                    if (!settingUp) SafetyButton("Remove it", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.delete)
                }
                else -> {
                    val label = if (state is ModelState.Paused) "Resume" else if (state is ModelState.Failed) "Try again" else "Download"
                    if (onWifi) {
                        SafetyButton(label, Modifier.fillMaxWidth()) { actions.start(false) }
                    } else {
                        SafetyButton("Wait for Wi‑Fi", Modifier.fillMaxWidth()) { actions.start(false) }
                        SafetyButton("$label with mobile data", Modifier.fillMaxWidth(), ButtonKind.Secondary) { actions.start(true) }
                    }
                    if (done > 0 && !settingUp) SafetyButton("Remove the download", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.delete)
                    else SafetyButton(later, Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.leave)
                }
            }
        },
    ) {
        DisplayText(title, Modifier.semantics { heading() }, style = SafetyType.headlineLarge, color = SafetyColor.Title)
        Spacer(Modifier.height(12.dp))
        Text(text, style = SafetyType.bodyLarge, color = SafetyColor.Grey)
    }
}

private fun why(failure: Failure, needed: String) = when (failure) {
    Failure.NO_SPACE -> "There isn’t enough room. Free up about $needed, then try again."
    Failure.WRONG_FILE -> "The file didn’t arrive as it should, so we threw it away. Please try again."
    Failure.NETWORK -> "The connection dropped. What you have is saved, so it will carry on from there."
    Failure.DISK -> "We couldn’t save it on this phone. Please try again."
    Failure.SERVER -> "The download isn’t available right now. Please try again later."
}

/** A ring around the mascot. The shield is centred by the middle of its shape, not of its box, so it sits true in the circle. */
@Composable
private fun ProgressMascot(state: ModelState, progress: Float) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), tween(400), label = "progress")
    Box(
        Modifier.size(208.dp).semantics {
            contentDescription = "Download"
            progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        },
        Alignment.Center,
    ) {
        val track = SafetyColor.Line
        val done = SafetyColor.Accent
        Canvas(Modifier.fillMaxSize()) {
            val width = 12.dp.toPx()
            val box = Size(size.width - width, size.height - width)
            val at = Offset(width / 2, width / 2)
            drawArc(track, 0f, 360f, false, at, box, style = Stroke(width))
            if (shown > 0f) drawArc(done, -90f, 360f * shown, false, at, box, style = Stroke(width, cap = StrokeCap.Round))
        }
        Mascot(Modifier.width(104.dp).padding(top = 4.dp), if (state is ModelState.Ready) Mood.On else Mood.Resting)
    }
}
