package app.safetykeyboard.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.detect.Action
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Someone the person can ask for a second opinion. */
data class Person(val name: String, val relation: String, val number: String, val id: String = UUID.randomUUID().toString())

enum class AlertState { OPEN, FINE, BLOCKED }

/** One flagged incoming message. Drafts are never saved, only messages that somebody else sent. */
data class Alert(
    val app: String,
    val from: String,
    val text: String,
    val verdict: Verdict,
    val time: Long,
    val state: AlertState = AlertState.OPEN,
    val id: String = UUID.randomUUID().toString(),
)

/** Keeps a list in memory for the screens, and an encrypted copy on disk. */
abstract class VaultList<T>(private val vault: Vault, private val file: String, private val io: CoroutineScope) {
    private val state = MutableStateFlow<List<T>>(emptyList())

    // Lazy, because it calls methods of the subclass, which does not exist yet at this point.
    private val loading = io.launch(start = CoroutineStart.LAZY) {
        for (wait in listOf(0L, 100L, 400L)) {
            delay(wait)
            if (load()) break
        }
    }

    /** False until the saved list has been read. Saving before that would replace it. */
    @Volatile private var known = false

    /** False while the phone would not let us read the list, so an empty one means nothing. */
    val readable: Boolean get() = known

    private fun load(): Boolean {
        if (!known) try {
            val saved = parse(vault.read(file))
            state.update { tidy(saved + it) }   // with what was added while the saved list was out of reach
            known = true
        } catch (_: VaultBusyException) {
        }
        return known
    }

    val items: StateFlow<List<T>>
        get() {
            loading.start()
            return state
        }

    protected abstract fun toJson(item: T): JSONObject
    protected abstract fun fromJson(o: JSONObject): T
    protected open fun tidy(items: List<T>): List<T> = items

    /** Changes show at once. The scope runs one job at a time, so writes land in order. */
    protected fun change(edit: (List<T>) -> List<T>): Job = io.launch {
        loading.join()
        val safe = load()
        state.update { tidy(edit(it)) }
        val now = state.value
        if (!safe) return@launch
        if (now.isEmpty()) vault.delete(file) else vault.write(file, JSONArray(now.map(::toJson)).toString())
    }

    /** Works even when the saved list cannot be read. */
    protected fun empty() {
        io.launch {
            loading.join()
            vault.delete(file)
            state.value = emptyList()
            known = true
        }
    }

    suspend fun loaded(): List<T> {
        loading.join()
        if (!known) io.launch { load() }.join()   // out of reach at the start, but perhaps not any more
        return state.value
    }

    private fun parse(text: String?): List<T> = try {
        val list = JSONArray(text ?: "[]")
        (0 until list.length()).map { fromJson(list.getJSONObject(it)) }
    } catch (_: JSONException) {
        emptyList()
    }
}

class PeopleStore(vault: Vault, io: CoroutineScope) : VaultList<Person>(vault, "people", io) {
    fun save(person: Person) = change { list ->
        if (list.any { it.id == person.id }) list.map { if (it.id == person.id) person else it } else list + person
    }

    fun remove(id: String) = change { list -> list.filter { it.id != id } }

    override fun toJson(item: Person): JSONObject =
        JSONObject().put("id", item.id).put("name", item.name).put("relation", item.relation).put("number", item.number)

    override fun fromJson(o: JSONObject) = Person(o.getString("name"), o.getString("relation"), o.getString("number"), o.getString("id"))
}

class AlertStore(vault: Vault, io: CoroutineScope, private val clock: () -> Long = System::currentTimeMillis) :
    VaultList<Alert>(vault, "alerts", io) {

    fun add(alert: Alert) = change { listOf(alert.copy(text = alert.text.take(MAX_TEXT))) + it }
    fun mark(id: String, state: AlertState) = change { list -> list.map { if (it.id == id) it.copy(state = state) else it } }
    fun remove(id: String) = change { list -> list.filter { it.id != id } }
    fun clear() = empty()

    /** The same message is still in the notification, for example after a restart of the phone. */
    suspend fun has(app: String, from: String, text: String, sentAt: Long): Boolean =
        loaded().any { it.app == app && it.from == from && it.text == text.take(MAX_TEXT) && sentAt <= it.time }

    /** Newest first, and nothing older than 30 days. */
    override fun tidy(items: List<Alert>): List<Alert> =
        items.filter { clock() - it.time < KEEP_MS }.sortedByDescending { it.time }.take(MAX_ALERTS)

    override fun toJson(item: Alert): JSONObject = JSONObject()
        .put("id", item.id).put("app", item.app).put("from", item.from).put("text", item.text).put("time", item.time)
        .put("state", item.state.name).put("label", item.verdict.label.id).put("confidence", item.verdict.confidence)
        .put("reasons", JSONArray(item.verdict.reasons)).put("action", item.verdict.action.id).put("source", item.verdict.source.name)

    override fun fromJson(o: JSONObject): Alert {
        val reasons = o.getJSONArray("reasons")
        return Alert(
            app = o.getString("app"), from = o.getString("from"), text = o.getString("text"), time = o.getLong("time"),
            state = AlertState.entries.firstOrNull { it.name == o.getString("state") } ?: AlertState.OPEN, id = o.getString("id"),
            verdict = Verdict(
                Label.of(o.getString("label")) ?: throw JSONException("label"), o.getDouble("confidence"),
                (0 until reasons.length()).map { reasons.getString(it) },
                Action.of(o.getString("action")) ?: throw JSONException("action"),
                Source.entries.firstOrNull { it.name == o.getString("source") } ?: Source.RULES,
            ),
        )
    }

    companion object {
        const val KEEP_DAYS = 30L
        private val KEEP_MS = TimeUnit.DAYS.toMillis(KEEP_DAYS)
        private const val MAX_ALERTS = 200
        private const val MAX_TEXT = 1_000
    }
}

/**
 * New words that the person uses, such as names, for the suggestions. Only the words: not where, when or next to what they
 * were typed. A word that was typed once is remembered in memory only. The second time makes it worth keeping.
 */
class OwnWords(vault: Vault, io: CoroutineScope) : VaultList<OwnWords.Word>(vault, "words", io) {
    data class Word(val word: String, val times: Int) {
        val key: String get() = word.lowercase(Locale.ROOT)
    }

    private val once = object : LinkedHashSet<String>() {
        override fun add(element: String): Boolean {
            if (size >= MAX_ONCE) remove(first())
            return super.add(element)
        }
    }

    private var seen: List<Word> = emptyList()
    private var lookedUp: Map<String, Word> = emptyMap()

    /** By their small letters. */
    val byKey: Map<String, Word>
        get() {
            val now = items.value
            if (now !== seen) {
                lookedUp = now.associateBy { it.key }
                seen = now
            }
            return lookedUp
        }

    /**
     * [sure] when the person put the word back after we had changed it. [exact] is false at the start of a sentence, where
     * a capital says nothing about the word.
     */
    fun used(word: String, sure: Boolean = false, exact: Boolean = true) {
        val key = word.lowercase(Locale.ROOT)
        val known = items.value.firstOrNull { it.key == key }
        when {
            known != null && known.times >= ENOUGH -> return   // often enough: nothing left to write down
            known == null && !sure && once.add(key) -> return
        }
        once.remove(key)
        change { list ->
            val old = list.firstOrNull { it.key == key }
            // The latest use goes first, so that the ones that have not been used for longest fall off the end.
            listOf(Word(if (old == null || exact) word else old.word, ((old?.times ?: 1) + 1).coerceAtMost(ENOUGH))) + list.filter { it.key != key }
        }
    }

    fun forget(word: String) {
        val key = word.lowercase(Locale.ROOT)
        once.remove(key)
        change { list -> list.filter { it.key != key } }
    }

    fun clear() {
        once.clear()
        empty()
    }

    override fun tidy(items: List<Word>) = items.distinctBy { it.key }.take(MAX_WORDS)
    override fun toJson(item: Word): JSONObject = JSONObject().put("word", item.word).put("times", item.times)
    override fun fromJson(o: JSONObject) = Word(o.getString("word"), o.getInt("times"))

    private companion object {
        const val ENOUGH = 6
        const val MAX_WORDS = 500
        const val MAX_ONCE = 200
    }
}

/** How many messages were checked on each day. Numbers only: nothing about who or what. */
class StatsStore(context: Context, private val today: () -> LocalDate = LocalDate::now) {
    data class Day(val date: LocalDate, val checked: Int)

    private val prefs: SharedPreferences = context.getSharedPreferences("stats", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val week: StateFlow<List<Day>> = state

    @Synchronized
    fun addChecked() {
        val key = today().toString()
        val oldest = today().minusDays(DAYS - 1L)
        prefs.edit {
            for (old in prefs.all.keys) if (runCatching { LocalDate.parse(old) < oldest }.getOrDefault(true)) remove(old)
            putInt(key, prefs.getInt(key, 0) + 1)
        }
        state.value = read()
    }

    fun refresh() {
        state.value = read()   // after midnight, "today" is another day
    }

    fun clear() {
        prefs.edit { clear() }
        state.value = read()
    }

    /** Seven days, oldest first, ending today. */
    private fun read(): List<Day> = (DAYS - 1 downTo 0).map { ago ->
        today().minusDays(ago.toLong()).let { Day(it, prefs.getInt(it.toString(), 0)) }
    }

    private companion object {
        const val DAYS = 7
    }
}
