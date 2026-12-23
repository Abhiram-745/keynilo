package app.safetykeyboard.family

import android.content.Context
import androidx.core.content.edit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** On a guardian's phone: shows each alert once, whether the ntfy app brought it or we found it ourselves. */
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
                remove(SEEN)
                remove(TOLD)   // the address stays: only the ntfy app can take that back
            }
            prefs.contains(SINCE) -> Unit
            else -> prefs.edit { putLong(SINCE, clock() / 1000 - CLOCKS_DIFFER) }
        }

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

    private companion object {
        const val SINCE = "since"
        const val SEEN = "seen"
        const val ADDRESS = "address"
        const val TOLD = "address_told"
        const val MOST = 5
        const val CLOCKS_DIFFER = 300L

        /** Longer than ntfy keeps a message, and shorter than a day: at the same time tomorrow it is another alert. */
        val REMEMBER_MS = TimeUnit.HOURS.toMillis(20)
    }
}
