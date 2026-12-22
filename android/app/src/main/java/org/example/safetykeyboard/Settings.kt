package org.example.safetykeyboard

import android.content.Context

/**
 * The user's choices. This is the only thing the app ever saves: no messages, no names, no history.
 * Everything starts switched off, and the user of the phone turns it on.
 */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var checkIncoming: Boolean
        get() = prefs.getBoolean("check_incoming", false)
        set(v) = prefs.edit().putBoolean("check_incoming", v).apply()

    var checkOutgoing: Boolean
        get() = prefs.getBoolean("check_outgoing", false)
        set(v) = prefs.edit().putBoolean("check_outgoing", v).apply()

    /** Send every message to the model, not just the ones the rules pick out. Catches more, uses more battery. */
    var thorough: Boolean
        get() = prefs.getBoolean("thorough", false)
        set(v) = prefs.edit().putBoolean("thorough", v).apply()

    /** Package names of the messaging apps to watch. Empty means none. */
    var watchedApps: Set<String>
        get() = prefs.getStringSet("watched_apps", emptySet()).orEmpty().toSet()
        set(v) = prefs.edit().putStringSet("watched_apps", v).apply()

    /** Phone number of someone the user trusts, typed in by the user. */
    var trustedNumber: String
        get() = prefs.getString("trusted_number", "").orEmpty()
        set(v) = prefs.edit().putString("trusted_number", v.trim()).apply()
}
