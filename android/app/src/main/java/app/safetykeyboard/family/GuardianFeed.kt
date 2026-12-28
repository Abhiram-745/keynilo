package app.safetykeyboard.family

import android.content.Context
import androidx.core.content.edit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** On a guardian's phone: shows each alert once, whether ntfy brought it or the family server. */
class GuardianFeed(
    context: Context,
    private val ntfy: Ntfy,
    private val clock: () -> Long = System::currentTimeMillis,
    /** While Android hides what we show, nothing counts as shown, and it comes up once it can. */
    private val mayShow: () -> Boolean = { true },
    private val show: (Notice) -> Unit,
) {
    private val prefs = context.getSharedPreferences("family_feed", Context.MODE_PRIVATE)

    /** Only while this phone belongs to a guardian. A new guardian hears about what comes next, and not about yesterday. */
    var open: Boolean
        get() = prefs.contains(SINCE)
        @Synchronized set(on) = when {
            !on -> {
                closed++
                prefs.edit {
                    remove(SINCE)
                    remove(KNOWN)
                    remove(SEEN)
                    // The address stays: only the ntfy app can take that back.
                }
            }
            prefs.contains(SINCE) -> Unit
            else -> prefs.edit {
                putLong(SINCE, clock() / 1000 - CLOCKS_DIFFER)
                putLong(KNOWN, clock() - CLOCKS_DIFFER * 1000)
            }
        }

    /** Counts how often it was closed, so that an answer that comes too late is not shown to whoever has the phone now. */
    private var closed = 0

    /** What the family server has. This is the sure way: it knows every alert, also those that ntfy would not take. */
    @Synchronized
    fun known(alerts: List<FamilyAlert>) {
        if (!open || !mayShow()) return
        val until = prefs.getLong(KNOWN, clock() - CLOCKS_DIFFER * 1000)
        // A little overlap, because two alerts at the same moment may not turn up in order. [isNew] sees to it that none is shown
        // twice, but it forgets, so an old one does not get a second chance.
        alerts.filter { it.sent > until || it.sent > until - OVERLAP_MS && clock() - it.sent < REMEMBER_MS / 2 }.sortedBy { it.sent }.map { Notice.of(it) }
            .filter(::isNew).takeLast(MOST).forEach(show)
        prefs.edit { putLong(KNOWN, maxOf(until, alerts.maxOfOrNull { it.sent } ?: 0)) }
    }

    /** Looks at the topic by itself. Out of reach is not worth a word: there is another look in a quarter of an hour. */
    suspend fun look(topic: String) {
        if (!open || !mayShow()) return
        val before = closed
        val since = prefs.getLong(SINCE, 0)
        val posted = try {
            ntfy.look(topic, since)
        } catch (_: FamilyException) {
            return
        }
        synchronized(this) {
            if (!open || closed != before) return
            posted.mapNotNull { it.notice }.filter(::isNew).takeLast(MOST).forEach(show)
            posted.maxOfOrNull { it.time }?.let { prefs.edit { putLong(SINCE, maxOf(it, since)) } }
        }
    }

    /** The ntfy app got one for us. */
    @Synchronized
    fun pushed(text: String) {
        if (open && mayShow()) Notice.of(text)?.takeIf(::isNew)?.let(show)
    }

    /** This phone has shown it. Any app can ask us to open a page about an alert, so the page asks here first. */
    fun hasShown(notice: Notice): Boolean = prefs.getStringSet(SEEN, emptySet()).orEmpty().any { it.substringAfter(':') == notice.key.toString() }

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

    // ── Google's bell ─────────────────────────────────────────────────────────────────────────────────

    private val bell = MutableStateFlow(prefs.contains(BELL))

    /** The server knows how to ring here, so alerts come at once. */
    val rings: StateFlow<Boolean> = bell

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
        const val MOST = 5
        const val CLOCKS_DIFFER = 300L
        const val OVERLAP_MS = 60_000L

        /** Longer than ntfy keeps a message, and shorter than a day: at the same time tomorrow it is another alert. */
        val REMEMBER_MS = TimeUnit.HOURS.toMillis(20)
    }
}
