package app.safetykeyboard.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import app.safetykeyboard.detect.Focus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** How sure we need to be before we say something. */
enum class Carefulness(val label: String, val help: String) {
    RELAXED("Relaxed", "Relaxed only speaks up about the strongest warning signs."),
    BALANCED("Balanced", "Balanced flags clear warning signs and skips most friendly banter."),
    CAREFUL("Careful", "Careful flags anything a bit unusual, so expect a few more nudges."),
}

/**
 * Who uses this phone. A teenager and somebody of eighty are tricked in other ways, need other words, and have other people to turn to.
 * [closer] is what is looked at more closely, until they choose for themselves.
 */
enum class Audience(val label: String, val help: String, val closer: Set<Focus> = emptySet()) {
    YOUNG("Under 19", "A closer look at strangers. Childline comes first.", setOf(Focus.STRANGERS)),
    ANYONE("Any age", "The same checks for everyone."),
    OLDER("Over 65", "A closer look at money scams. Calling someone comes first.", setOf(Focus.MONEY)),
}

/** What somebody has Kaution for. It is asked once, while setting up, and decides which steps they get. */
enum class Who { SOLO, HELPER, HELPED }

/** Light or dark, for the app and the keyboard. [SYSTEM] does what the phone does. */
enum class Appearance(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/**
 * The person's choices. No messages, names of senders or phone numbers are kept here: those are in [Vault].
 * Everything starts switched off, and the person who uses the phone turns it on.
 */
class Settings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** A copy of everything, for screens to watch. */
    data class Snapshot(
        val onboarded: Boolean,
        val name: String,
        val checkIncoming: Boolean,
        val checkOutgoing: Boolean,
        val carefulness: Carefulness,
        val largerText: Boolean,
        val watchedApps: Set<String>,
        val alertsSeen: Long,
        val mobileDataAllowed: Boolean,
        val suggestWords: Boolean,
        val fixTypos: Boolean,
        val glideTyping: Boolean,
        val learnWords: Boolean,
        val appearance: Appearance = Appearance.SYSTEM,
        val checkAllMessages: Boolean = true,
        val skippedApps: Set<String> = emptySet(),
        val familyWanted: Boolean = false,
        val island: Boolean = false,
        val islandChecks: Boolean = true,
        val islandRests: Boolean = true,
        val islandNudge: Nudge = Nudge(),
        val checkEverything: Boolean = false,
        val islandOfPhone: Boolean = true,
        val audience: Audience = Audience.ANYONE,
        val simpleHome: Boolean = false,
        val checkLinks: Boolean = false,
        val checkPages: Boolean = false,
        val closer: Set<Focus> = emptySet(),
        val readAloud: Boolean = false,
    )

    /** Went through all of setting up, or said that it was done already. */
    var onboarded by Flag("onboarded")

    /** Got as far as Android's switches while setting up. Whoever closes the app on the way carries on there. */
    var setupBegun by Flag("setup_begun")

    /** Chose family mode while setting up, and is not in a family yet. By itself this sends nothing and needs no account. */
    var familyWanted by Flag("family_wanted")

    var who: Who
        get() = Who.entries.firstOrNull { it.name == prefs.getString("who", null) } ?: Who.SOLO
        set(v) = prefs.edit { putString("who", v.name) }

    /** A home with a few big buttons, for somebody who is looked out for. */
    var simpleHome by Flag("simple_home")

    /** Look at a link before it opens. Only works while Android sends links to us: web/LinkGuard. */
    var checkLinks by Flag("check_links")

    /** Which app opened links before that, and gets the good ones. */
    var browser by Text("browser")

    /** Look for dangerous pages in a browser. Android has a switch of its own for it: web/PageGuard. */
    var checkPages by Flag("check_pages")

    /** Home offers both until their page was opened once. */
    var sawWeb by Flag("saw_web")

    /** Open invitations that went out to somebody, so that the next person gets another one. Only good for telling them apart. */
    var sentInvites: Set<String>
        get() = prefs.getStringSet("sent_invites", emptySet()).orEmpty().toSet()
        set(v) = prefs.edit { putStringSet("sent_invites", v) }

    /** What to call the person on the home screen. Optional. */
    var name by Text("name")

    var checkIncoming: Boolean
        get() = prefs.getBoolean("check_incoming", false)
        set(v) = prefs.edit { putBoolean("check_incoming", v); putLong("listened_until", System.currentTimeMillis()) }

    /** When the newest notification that we looked at arrived. Nothing older than the person's last choice is ever read. */
    var listenedUntil: Long
        get() = prefs.getLong("listened_until", 0)
        set(v) = prefs.edit { putLong("listened_until", v) }

    var checkOutgoing by Flag("check_outgoing")

    var carefulness: Carefulness
        get() = Carefulness.entries.firstOrNull { it.name == prefs.getString("carefulness", null) } ?: Carefulness.BALANCED
        set(v) = prefs.edit { putString("carefulness", v.name) }

    var largerText by Flag("larger_text")

    /** Who reads the alerts on this phone. It changes their words, who can be called, and what is looked at more closely. It never leaves the phone. */
    var audience: Audience
        get() = Audience.entries.firstOrNull { it.name == prefs.getString("audience", null) } ?: Audience.ANYONE
        set(v) = prefs.edit { putString("audience", v.name) }

    /** What is looked at more closely. It goes with their age until somebody has flipped a switch. */
    val closer: Set<Focus> get() = Focus.entries.filter { prefs.getBoolean("closer_${it.id}", it in audience.closer) }.toSet()

    fun lookCloser(at: Focus, on: Boolean) = prefs.edit { putBoolean("closer_${at.id}", on) }

    /** A button on every alert that reads it out. It comes with their age as well. */
    var readAloud: Boolean
        get() = prefs.getBoolean("read_aloud", audience == Audience.OLDER)
        set(v) = prefs.edit { putBoolean("read_aloud", v) }

    /** They say who uses this phone. What was flipped by hand for somebody of another age no longer fits. */
    fun choose(whose: Audience) {
        if (whose == audience) return
        prefs.edit {
            putString("audience", whose.name)
            Focus.entries.forEach { remove("closer_${it.id}") }
            remove("read_aloud")
            if (whose == Audience.OLDER) putBoolean("larger_text", true)
        }
    }

    var appearance: Appearance
        get() = Appearance.entries.firstOrNull { it.name == prefs.getString("appearance", null) } ?: Appearance.SYSTEM
        set(v) = prefs.edit { putString("appearance", v.name) }

    /** Package names of the messaging apps to watch when [checkAllMessages] is off. Empty means none. */
    var watchedApps: Set<String>
        get() = prefs.getStringSet("watched_apps", emptySet()).orEmpty().toSet()
        set(v) = prefs.edit { putStringSet("watched_apps", v); putLong("listened_until", System.currentTimeMillis()) }

    /** They have chosen before, and none is a choice too. */
    val appsChosen: Boolean get() = prefs.contains("watched_apps")

    /** Protect all messaging, email and social apps automatically, except those in [skippedApps]. */
    var checkAllMessages by Flag("check_all_messages", usually = true)

    /** Package names excluded from automatic checking when [checkAllMessages] is on. */
    var skippedApps: Set<String>
        get() = prefs.getStringSet("skipped_apps", emptySet()).orEmpty().toSet()
        set(v) = prefs.edit { putStringSet("skipped_apps", v); putLong("listened_until", System.currentTimeMillis()) }

    /** True when [app] is eligible for incoming/outgoing checks under the user's current scope choice. */
    fun watches(app: String): Boolean = if (checkAllMessages) app !in skippedApps else app in watchedApps

    /** With [checkAllMessages], also look at alerts from apps that are neither for messages nor for email. */
    var checkEverything: Boolean
        get() = prefs.getBoolean("check_everything", false)
        set(v) = prefs.edit { putBoolean("check_everything", v); putLong("listened_until", System.currentTimeMillis()) }

    /** The island at the top of the screen. Android has a switch of its own for it, so this alone does not show it. */
    var island by Flag("island")

    /** Also a tick for messages that look fine, and not just the warnings. */
    var islandChecks by Flag("island_checks", usually = true)

    /** The island stays around the camera when there is nothing to say. */
    var islandRests by Flag("island_rests", usually = true)

    /** On a phone that has an island of its own, warnings go in that one. */
    var islandOfPhone by Flag("island_of_phone", usually = true)

    /** The person has been to these switches of a Xiaomi phone, which does not always tell us how they stand. */
    var sawAutostart by Flag("saw_autostart")
    var sawBatterySaver by Flag("saw_battery_saver")

    /** Home offers the island until its page was opened once. */
    var sawIsland by Flag("saw_island")

    /** How far the person has moved the island from where the phone says its camera is, in dp. */
    data class Nudge(val x: Int = 0, val y: Int = 0, val size: Int = 0) {
        fun within() = Nudge(x.coerceIn(-40, 40), y.coerceIn(-30, 30), size.coerceIn(-20, 30))
    }

    var islandNudge: Nudge
        get() = Nudge(prefs.getInt("island_x", 0), prefs.getInt("island_y", 0), prefs.getInt("island_size", 0))
        set(v) = v.within().let { prefs.edit { putInt("island_x", it.x); putInt("island_y", it.y); putInt("island_size", it.size) } }

    /** When the alert list was last opened, for the dot on the bell. */
    var alertsSeen: Long
        get() = prefs.getLong("alerts_seen", 0)
        set(v) = prefs.edit { putLong("alerts_seen", v) }

    /** The person agreed to use mobile data for the model download. */
    var mobileDataAllowed by Flag("mobile_data")

    /** Words above the keys. These need no permission, because they come from a list in the app and nothing is kept. */
    var suggestWords by Flag("suggest_words", usually = true)

    /** Space mends a slip, and Delete takes that back. */
    var fixTypos by Flag("fix_typos", usually = true)

    /** Sliding a finger from letter to letter writes a word. */
    var glideTyping by Flag("glide_typing", usually = true)

    /** Keeps new words that are used more than once. Off until the person has agreed to it. */
    var learnWords by Flag("learn_words")

    /** The person agreed to what the keyboard reads and keeps. Somebody who has switched learning off keeps it off. */
    fun agreeToKeyboard() {
        checkOutgoing = true
        if (!prefs.contains("learn_words")) learnWords = true
    }

    private fun read() = Snapshot(
        onboarded, name, checkIncoming, checkOutgoing, carefulness, largerText, watchedApps, alertsSeen, mobileDataAllowed,
        suggestWords, fixTypos, glideTyping, learnWords, appearance, checkAllMessages, skippedApps, familyWanted,
        island, islandChecks, islandRests, islandNudge, checkEverything, islandOfPhone, audience, simpleHome, checkLinks, checkPages, closer, readAloud,
    )

    private inner class Flag(private val key: String, private val usually: Boolean = false) {
        operator fun getValue(owner: Any?, p: Any?): Boolean = prefs.getBoolean(key, usually)
        operator fun setValue(owner: Any?, p: Any?, v: Boolean) = prefs.edit { putBoolean(key, v) }
    }

    private inner class Text(private val key: String) {
        operator fun getValue(owner: Any?, p: Any?): String = prefs.getString(key, "").orEmpty()
        operator fun setValue(owner: Any?, p: Any?, v: String) = prefs.edit { putString(key, v.trim()) }
    }

    // Last in the class, because reading everything needs the properties above to exist first.
    private val state = MutableStateFlow(read())
    val snapshot: StateFlow<Snapshot> = state

    // Held in a field on purpose: SharedPreferences only keeps weak references to its listeners.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> state.value = read() }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        @Volatile private var instance: Settings? = null

        fun get(context: Context): Settings = instance ?: synchronized(this) {
            instance ?: Settings(context.applicationContext).also { instance = it }
        }

        internal fun forgetInstance() {
            instance = null
        }
    }
}
