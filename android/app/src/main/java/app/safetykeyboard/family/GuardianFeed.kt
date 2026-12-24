package app.safetykeyboard.family

import android.content.Context
import androidx.core.content.edit
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** On a guardian's phone: shows each alert once, whether ntfy brought it or the family server. */
class GuardianFeed(
    context: Context,
    private val ntfy: Ntfy,
    private val clock: () -> Long = System::currentTimeMillis,
    private val show: (Notice) -> Unit,
) {
    private val prefs = context.getSharedPreferences("family_feed", Context.MODE_PRIVATE)

    /** Only while this phone belongs to a guardian. A new guardian hears about what comes next, and not about yesterday. */
    var open: Boolean
        get() = prefs.contains(SINCE)
        set(on) = when {
            !on -> prefs.edit {
                remove(SINCE)
                remove(KNOWN)
                remove(SEEN)
                remove(TOLD)   // the address stays: only the ntfy app can take that back
            }
            prefs.contains(SINCE) -> Unit
            else -> prefs.edit {
                putLong(SINCE, clock() / 1000 - CLOCKS_DIFFER)
                putLong(KNOWN, clock() - CLOCKS_DIFFER * 1000)
            }
        }

    /** What the family server has. This is the sure way: it knows every alert, also those that ntfy would not take. */
    fun known(alerts: List<FamilyAlert>) {
        if (!open) return
        val until = prefs.getLong(KNOWN, clock() - CLOCKS_DIFFER * 1000)
        // A little overlap, because two alerts at the same moment may not turn up in order. [isNew] sees to it that none is shown
        // twice, but it forgets, so an old one does not get a second chance.
        alerts.filter { it.sent > until || it.sent > until - OVERLAP_MS && clock() - it.sent < REMEMBER_MS / 2 }.sortedBy { it.sent }.map { Notice(it.kind, "${it.name} · ${it.clock ?: time(it.at)}") }
            .filter(::isNew).takeLast(MOST).forEach(show)
        prefs.edit { putLong(KNOWN, maxOf(until, alerts.maxOfOrNull { it.sent } ?: 0)) }
    }

    private fun time(at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

    /** Looks at the topic by itself. Out of reach is not worth a word: there is another look in a quarter of an hour. */
    suspend fun look(topic: String) {
        if (!open) return
        val since = prefs.getLong(SINCE, 0)
        val posted = try {
            ntfy.look(topic, since)
        } catch (_: FamilyException) {
            return
        }
        posted.mapNotNull { it.notice }.filter(::isNew).takeLast(MOST).forEach(show)
        posted.maxOfOrNull { it.time }?.let { prefs.edit { putLong(SINCE, maxOf(it, since)) } }
    }

    /** The ntfy app got one for us. */
    fun pushed(text: String) {
        if (open) Notice.of(text)?.takeIf(::isNew)?.let(show)
    }

    @Synchronized
    private fun isNew(notice: Notice): Boolean {
        val now = clock()
        val seen = prefs.getStringSet(SEEN, emptySet()).orEmpty().filter { now - it.substringBefore(':').toLong() < REMEMBER_MS }
        if (seen.any { it.substringAfter(':') == notice.key.toString() }) return false
        prefs.edit { putStringSet(SEEN, (seen + "$now:${notice.key}").toSet()) }
        return true
    }

    // ── The ntfy app ──────────────────────────────────────────────────────────────────────────────────

    private val where = MutableStateFlow(prefs.getString(ADDRESS, null))

    /** Where the ntfy app listens for us. Then alerts come at once. Null without that app. */
    val address: StateFlow<String?> = where

    fun moved(address: String?) {
        where.value = address?.takeIf(ntfy::isOurs)
        prefs.edit { putString(ADDRESS, where.value) }
    }

    /** The address that the server does not know yet, and what to call once it does. Null when there is nothing to tell it. */
    fun newAddress(): Pair<String?, () -> Unit>? {
        val now = where.value
        return if (now == prefs.getString(TOLD, null)) null else now to { prefs.edit { putString(TOLD, now) } }
    }

    // ── Google's bell ─────────────────────────────────────────────────────────────────────────────────

    private val bell = MutableStateFlow(prefs.contains(BELL))

    /** The server knows how to ring here, so alerts come at once. */
    val rings: StateFlow<Boolean> = bell

    fun knowsBell(number: String): Boolean = prefs.getString(BELL, null) == number

    fun bellTold(number: String?) {
        prefs.edit { if (number == null) remove(BELL) else putString(BELL, number) }
        bell.value = number != null
    }

    private companion object {
        const val SINCE = "since"
        const val KNOWN = "known"
        const val SEEN = "seen"
        const val ADDRESS = "address"
        const val BELL = "bell"
        const val TOLD = "address_told"
        const val MOST = 5
        const val CLOCKS_DIFFER = 300L
        const val OVERLAP_MS = 60_000L

        /** Longer than ntfy keeps a message, and shorter than a day: at the same time tomorrow it is another alert. */
        val REMEMBER_MS = TimeUnit.HOURS.toMillis(20)
    }
}
