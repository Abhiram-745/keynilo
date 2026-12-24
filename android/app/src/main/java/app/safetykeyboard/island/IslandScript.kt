package app.safetykeyboard.island

import app.safetykeyboard.advice.Explain
import app.safetykeyboard.data.Alert
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What kind of thing is being checked, for the little picture inside the ring. */
enum class Kind { Mail, Chat, Other }

/** What the island says about a flagged message. It has no room for the message or its sender: anyone can see the screen. */
data class Note(val title: String, val about: String, val calm: Boolean, val alert: Alert? = null) {
    companion object {
        fun of(alert: Alert, appName: String) = Note(Explain.headline(alert.verdict), "${Explain.category(alert.verdict).title}, in $appName", alert.verdict.isCrisis, alert)
    }
}

/** What the island looks like. */
sealed interface Face {
    /** Not there at all. The window is gone too, so it costs nothing. */
    data object Hidden : Face

    /** Small, beside the camera. */
    data class Checking(val kind: Kind) : Face
    data class Fine(val kind: Kind) : Face
    data class Noticed(val note: Note) : Face

    /** Open, with words and buttons. */
    data class Speaking(val note: Note) : Face

    /** A drop under the clock, until the person has a moment. */
    data class Waiting(val note: Note) : Face
}

/**
 * Decides what the island shows and for how long. Everything here happens on one thread.
 *
 * [patience] stretches a time for people who have asked Android for more of it.
 */
class IslandScript(private val scope: CoroutineScope, private val patience: (Long) -> Long = { it }, private val now: () -> Long) {
    private val state = MutableStateFlow<Face>(Face.Hidden)
    val face: StateFlow<Face> = state

    private var next: Job? = null
    private var checks = 0
    private var since = 0L

    private fun then(steps: suspend CoroutineScope.() -> Unit) {
        next?.cancel()
        next = scope.launch(block = steps)
    }

    /** A check has started. A warning that is already there is never replaced by one. */
    fun checking(kind: Kind) {
        checks++
        when (state.value) {
            is Face.Checking -> next?.cancel()
            Face.Hidden, is Face.Fine -> {
                next?.cancel()
                state.value = Face.Checking(kind)
                since = now()
            }
            else -> Unit
        }
    }

    /** That check is over, and there is nothing to say about it. */
    fun fine() {
        checks = (checks - 1).coerceAtLeast(0)
        val face = state.value as? Face.Checking ?: return
        if (checks > 0) return
        then {
            delay(LOOK - (now() - since))   // most checks take a few milliseconds, and nobody would see those
            state.value = Face.Fine(face.kind)
            delay(NOD)
            state.value = Face.Hidden
        }
    }

    /** That check found something. The island stays small for [hold] ms first, while Android's own banner is in the way. */
    fun warn(note: Note, hold: Long = 0) {
        checks = (checks - 1).coerceAtLeast(0)
        val end = now() + hold
        val look = if (state.value is Face.Checking) LOOK - (now() - since) else 0
        then {
            delay(look)
            state.value = Face.Noticed(note)
            delay((end - now()).coerceAtLeast(GLANCE))
            speak(note)
        }
    }

    private suspend fun speak(note: Note) {
        state.value = Face.Speaking(note)
        delay(patience(READ))
        state.value = Face.Waiting(note)
        delay(patience(WAIT))
        state.value = Face.Hidden
    }

    /** The drop was tapped. */
    fun recall() {
        val note = (state.value as? Face.Waiting)?.note ?: return
        then { speak(note) }
    }

    fun dismiss() {
        next?.cancel()
        state.value = Face.Hidden
    }

    companion object {
        const val LOOK = 900L
        const val NOD = 1_300L
        const val GLANCE = 700L
        const val READ = 12_000L
        const val WAIT = 3 * 60_000L
    }
}
