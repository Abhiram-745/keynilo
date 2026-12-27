package app.safetykeyboard.ui.screens

import android.text.format.Formatter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.detect.Trial
import app.safetykeyboard.model.Connection
import app.safetykeyboard.model.Failure
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.art.Acting
import app.safetykeyboard.ui.art.Actor
import app.safetykeyboard.ui.components.BackButton
import app.safetykeyboard.ui.components.ButtonKind
import app.safetykeyboard.ui.components.DisplayText
import app.safetykeyboard.ui.components.SafetyButton
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.SafetyType

class ModelActions(
    val back: () -> Unit = {},
    val start: (mobileData: Boolean) -> Unit = {},
    val pause: () -> Unit = {},
    val delete: () -> Unit = {},
    val leave: () -> Unit = {},
    val tryOut: () -> Unit = {},
)

/** The download. It is optional, and the screen says so: the rules are already checking. */
@Composable
fun ModelScreen(
    state: ModelState,
    total: Long,
    connection: Connection,
    settingUp: Boolean,
    actions: ModelActions,
    titleAdd: String = "Add the smarter AI checker",
    readyBody: String = "The smarter checker is on this phone. It works with no internet.",
    fallbackHint: String = "Built-in rules check your messages until then.",
    /** Null for a download that cannot be tried out like this. */
    trial: Trial? = null,
) {
    val context = LocalContext.current
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
    val done = if (state is ModelState.Verifying || state is ModelState.Ready) total else state.done
    val offline = connection == Connection.OFFLINE
    val here = if (done > 0) "${size(done)} of ${size(total)} is here. " else ""
    val (title, text) = when (state) {
        is ModelState.Waiting -> when {
            offline -> "You’re offline" to
                "${here}It will ${if (done > 0) "carry on" else "start"} by itself when you’re ${if (state.wifiOnly) "on Wi‑Fi" else "back online"}. $fallbackHint"
            state.wifiOnly && connection == Connection.MOBILE -> "Waiting for Wi‑Fi" to
                "${here}It will ${if (done > 0) "carry on" else "start"} by itself. You can close this page. $fallbackHint"
            state.again -> "The connection dropped" to "${here}We’ll try again soon, or you can try now."
            else -> "Starting" to "${here}You can close this page and it will carry on."
        }
        is ModelState.Downloading -> "${state.percent(total)}% done" to "${size(done)} of ${size(total)}. You can close this page and it will carry on."
        is ModelState.Verifying -> "Checking it" to "Making sure that every part arrived safely."
        is ModelState.Paused -> "Paused" to "${here}Carry on whenever you like."
        is ModelState.Failed -> "It stopped" to why(state.why, size(total - done))
        ModelState.Ready -> when (trial) {
            null -> "It’s ready" to readyBody
            Trial.Busy -> "Trying it out" to "We’ve given it a made-up scam to read. The first time takes a little longer."
            is Trial.Works -> "It’s working" to "It read a made-up scam and spotted it in ${if (trial.seconds == 1) "a second" else "${trial.seconds} seconds"}. It works on this phone, with no internet."
            Trial.NoRoom -> "It needs more memory" to "Other apps are using too much right now. Built-in rules check your messages until there’s room. Close a few apps, then try it again."
            Trial.TooSlow -> "It’s too slow right now" to "It didn’t answer in time, so built-in rules check your messages. Your phone may be busy. Try it again in a minute."
            Trial.Failed -> "It didn’t work" to "Built-in rules are checking your messages. Try it again in a few minutes. If that doesn’t help, remove it and download it again."
        }
        else -> titleAdd to "A one-time download of ${size(total)}. " + when (connection) {
            Connection.WIFI -> fallbackHint
            Connection.MOBILE -> "You’re on mobile data, so you may want to wait for Wi‑Fi. $fallbackHint"
            Connection.OFFLINE -> "You’re offline right now, so it will start when you’re on Wi‑Fi. $fallbackHint"
        }
    }
    val later = if (settingUp) "Do this later" else "Not now"
    SetupPage(
        top = { BackButton(onClick = actions.back) },
        artHeight = 256.dp,
        art = { modifier -> BoxWithConstraints(modifier.padding(vertical = 24.dp), Alignment.Center) { ProgressPicture(done.toFloat() / total, offline && state is ModelState.Waiting, minOf(maxHeight, 224.dp)) } },
        buttons = {
            when (state) {
                is ModelState.Downloading, is ModelState.Waiting, is ModelState.Verifying -> {
                    SafetyButton(if (settingUp) "Carry on" else "Done", Modifier.fillMaxWidth(), onClick = actions.leave)
                    if (state is ModelState.Waiting && state.wifiOnly && connection == Connection.MOBILE) {
                        SafetyButton("Use mobile data", Modifier.fillMaxWidth(), ButtonKind.Secondary) { actions.start(true) }
                    } else if (state is ModelState.Waiting && state.again && !offline) {
                        SafetyButton("Try now", Modifier.fillMaxWidth(), ButtonKind.Secondary) { actions.start(!state.wifiOnly) }
                    } else {
                        SafetyButton("Pause", Modifier.fillMaxWidth(), ButtonKind.Secondary, enabled = state !is ModelState.Verifying, onClick = actions.pause)
                    }
                }
                ModelState.Ready -> {
                    SafetyButton(if (settingUp) "Carry on" else "Done", Modifier.fillMaxWidth(), onClick = actions.leave)
                    if (trial != null) SafetyButton("Try it again", Modifier.fillMaxWidth(), ButtonKind.Secondary, enabled = trial != Trial.Busy, onClick = actions.tryOut)
                    if (!settingUp) SafetyButton("Remove it", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.delete)
                }
                else -> {
                    val label = if (state is ModelState.Paused) "Resume" else if (state is ModelState.Failed) "Try again" else "Download"
                    if (connection == Connection.WIFI) {
                        SafetyButton(label, Modifier.fillMaxWidth()) { actions.start(false) }
                    } else {
                        SafetyButton("Wait for Wi‑Fi", Modifier.fillMaxWidth()) { actions.start(false) }
                        if (!offline) SafetyButton("$label with mobile data", Modifier.fillMaxWidth(), ButtonKind.Secondary) { actions.start(true) }
                    }
                    if (done > 0 && !settingUp) SafetyButton("Remove the download", Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.delete)
                    else SafetyButton(later, Modifier.fillMaxWidth(), ButtonKind.Secondary, onClick = actions.leave)
                }
            }
        },
    ) {
        // Said aloud when it changes, except for every single percent. The ring can be asked for those.
        val spoken = Modifier.semantics { heading(); if (state !is ModelState.Downloading) liveRegion = LiveRegionMode.Polite }
        DisplayText(title, spoken, style = SafetyType.headlineLarge, color = SafetyColor.Title)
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

/** A ring around somebody who puts books on a shelf, or sits on a train without a connection. */
@Composable
private fun ProgressPicture(progress: Float, offline: Boolean, diameter: Dp) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), tween(400), label = "progress")
    Box(
        Modifier.size(diameter).semantics {
            contentDescription = "Download"
            progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        },
        Alignment.Center,
    ) {
        val track = SafetyColor.Line
        val done = SafetyColor.Accent
        Canvas(Modifier.fillMaxSize()) {
            val width = size.width * 12 / 208
            val box = Size(size.width - width, size.height - width)
            val at = Offset(width / 2, width / 2)
            drawArc(track, 0f, 360f, false, at, box, style = Stroke(width))
            if (shown > 0f) drawArc(done, -90f, 360f * shown, false, at, box, style = Stroke(width, cap = StrokeCap.Round))
        }
        if (offline) Acting(Actor.Train, Modifier.size(diameter * .86f).clip(CircleShape))
        else Acting(Actor.Books, Modifier.width(diameter * .7f).aspectRatio(Actor.Books.shape))
    }
}
