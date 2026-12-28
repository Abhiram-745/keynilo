package app.safetykeyboard.family

import android.content.Context
import androidx.core.content.edit
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.Focus
import org.json.JSONException
import org.json.JSONObject

/**
 * What a guardian may change on the phone of a member who said yes to that. There is no switch in here that turns a check off,
 * and nothing about messages, apps or how old somebody is. The database refuses everything else as well.
 */
data class SharedSettings(
    val largerText: Boolean = false,
    val simpleHome: Boolean = false,
    val money: Boolean = false,
    val strangers: Boolean = false,
    val careful: Carefulness = Carefulness.BALANCED,
) {
    fun toJson(): JSONObject = JSONObject().put("larger_text", largerText).put("simple_home", simpleHome).put("money", money).put("strangers", strangers)
        .put("careful", careful.name.lowercase())

    /** What is different from [before], in words for the one whose phone it is. */
    fun since(before: SharedSettings): List<String> = buildList {
        fun flip(name: String, now: Boolean, then: Boolean) {
            if (now != then) add("$name is ${if (now) "on" else "off"}")
        }
        flip("Larger text", largerText, before.largerText)
        flip("Simple home", simpleHome, before.simpleHome)
        flip("Closer look at money scams", money, before.money)
        flip("Closer look at strangers", strangers, before.strangers)
        if (careful != before.careful) add("Checks are set to ${careful.label}")
    }

    /** These settings, but wherever [mine] went another way than [base], that counts. */
    fun keeping(mine: SharedSettings, base: SharedSettings): SharedSettings {
        fun <T> pick(of: (SharedSettings) -> T): T = if (of(this) != of(base)) of(this) else of(mine)
        return SharedSettings(pick { it.largerText }, pick { it.simpleHome }, pick { it.money }, pick { it.strangers }, pick { it.careful })
    }

    companion object {
        fun of(o: JSONObject) = SharedSettings(
            o.getBoolean("larger_text"), o.getBoolean("simple_home"), o.getBoolean("money"), o.getBoolean("strangers"),
            Carefulness.entries.firstOrNull { it.name.lowercase() == o.getString("careful") } ?: throw JSONException("careful"),
        )
    }
}

/** Where the settings of this phone are kept, and what the server and this phone last agreed on. */
interface SettingsDesk {
    /** [revision] of the server for [member], with what the settings were then. */
    data class Agreed(val member: String, val revision: Int, val settings: SharedSettings)

    var now: SharedSettings
    var agreed: Agreed?

    /** A guardian changed something, and whoever uses this phone has to hear about it. */
    fun tell(who: String, changes: List<String>)
}

class PhoneDesk(private val context: Context, private val settings: Settings) : SettingsDesk {
    private val prefs = context.getSharedPreferences("family_settings", Context.MODE_PRIVATE)

    override var now: SharedSettings
        get() = SharedSettings(settings.largerText, settings.simpleHome, Focus.MONEY in settings.closer, Focus.STRANGERS in settings.closer, settings.carefulness)
        set(v) {
            val old = now
            if (v.largerText != old.largerText) settings.largerText = v.largerText
            if (v.simpleHome != old.simpleHome) settings.simpleHome = v.simpleHome
            if (v.money != old.money) settings.lookCloser(Focus.MONEY, v.money)
            if (v.strangers != old.strangers) settings.lookCloser(Focus.STRANGERS, v.strangers)
            if (v.careful != old.careful) settings.carefulness = v.careful
        }

    override var agreed: SettingsDesk.Agreed?
        get() = try {
            prefs.getString("settings", null)?.let { SettingsDesk.Agreed(prefs.getString("member", "").orEmpty(), prefs.getInt("revision", 0), SharedSettings.of(JSONObject(it))) }
        } catch (_: JSONException) {
            null
        }
        set(v) = prefs.edit {
            clear()
            if (v != null) putString("member", v.member).putInt("revision", v.revision).putString("settings", v.settings.toJson().toString())
        }

    override fun tell(who: String, changes: List<String>) = FamilyNotes.changed(context, who, changes)
}
