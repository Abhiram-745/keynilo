package app.safetykeyboard.family

import app.safetykeyboard.BuildConfig
import app.safetykeyboard.data.Vault
import app.safetykeyboard.data.VaultList
import java.io.IOException
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Guardians hear about high-risk messages. Members are the ones they hear about, if they said yes to that. */
enum class Role(val id: String) {
    GUARDIAN("guardian"), MEMBER("member");

    companion object {
        fun of(id: String): Role = entries.firstOrNull { it.id == id } ?: throw JSONException("role")
    }
}

/**
 * [shares] is true for a member who agreed to alerts. [settings] are there for one who lets guardians change them: guardians see
 * them, and on a member's phone only their own are known. [changedBy] is the guardian who changed them last, or null for the member.
 */
data class Member(
    val id: String, val name: String, val role: Role, val shares: Boolean = false,
    val settings: SharedSettings? = null, val revision: Int = 0, val changedBy: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("role", role.id).put("shares_alerts", shares).apply {
        if (settings != null) put("settings", settings.toJson()).put("settings_rev", revision).putOpt("settings_by", changedBy)
    }

    companion object {
        fun of(o: JSONObject): Member {
            val settings = if (o.isNull("settings")) null else SharedSettings.of(o.getJSONObject("settings"))
            return Member(
                o.getString("id"), o.getString("name"), Role.of(o.getString("role")), o.getBoolean("shares_alerts"),
                settings, o.optInt("settings_rev"), if (settings == null || o.isNull("settings_by")) null else o.getString("settings_by"),
            )
        }
    }
}

/** [topic] is where the alerts of this family are posted. Whoever knows it can read them, so it is kept like a password. Only guardians get it: for a member it is empty. */
data class Family(val name: String, val topic: String, val me: String, val members: List<Member>) {
    val mine: Member? get() = members.firstOrNull { it.id == me }
    val guarding: Boolean get() = mine?.role == Role.GUARDIAN
    val sharing: Boolean get() = mine?.shares == true
    val guardians: List<Member> get() = members.filter { it.role == Role.GUARDIAN }

    fun toJson(): JSONObject = JSONObject().put("name", name).put("topic", topic).put("me", me).put(
        "members", JSONArray(members.map { it.toJson() }),
    )

    companion object {
        /** What the server says about a family, which is also how it is kept on the phone. */
        fun of(o: JSONObject): Family {
            val members = o.getJSONArray("members")
            return Family(o.getString("name"), o.getString("topic"), o.getString("me"), (0 until members.length()).map { Member.of(members.getJSONObject(it)) })
        }
    }
}

/** A code that lets one person in, until [until]. */
data class Invite(val code: String, val role: Role, val until: Long) {
    /** In two halves, which is easier to read out. */
    val spoken: String get() = code.chunked(4).joinToString("-")

    /** Opens the app with the code filled in, or a page that says how to get the app. A browser keeps what comes after the # to itself, so the website never learns the code. */
    val link: String get() = "${BuildConfig.INVITE_URL}#$code"

    companion object {
        private val shape = Regex("[2-9A-HJ-NP-Z]{8}")

        /** The code out of such a link. Any app can hand us one, so everything else is refused. The page itself uses the short kind, from its button. */
        fun codeIn(link: String): String? =
            listOf("${BuildConfig.INVITE_URL}#", "kaution://join/", "keynilo://join/").firstOrNull(link::startsWith)?.let { link.removePrefix(it).uppercase(Locale.ROOT) }?.takeIf(shape::matches)
    }
}

/** Whose family a code belongs to, for somebody who has not said yes to it yet. */
data class Invitation(val family: String, val role: Role, val guardians: List<String>)

/** What a guardian can look back on. There is no message in it, because the server has none. */
data class FamilyAlert(val kind: RiskKind, val name: String, val at: Long, /** When the server took it in. */ val sent: Long = at, /** "14:32", as it was on the member's phone. */ val clock: String? = null, /** Whose it was: two people can have the same name. */ val member: String? = null)

/** The family that this phone belongs to, encrypted. A list of one or none. */
class FamilyStore(vault: Vault, io: CoroutineScope) : VaultList<Family>(vault, "family", io) {
    /** Waits until it is done: whoever says no to alerts must not be overtaken by one. */
    suspend fun keep(family: Family?) = change { listOfNotNull(family) }.join()
    override fun toJson(item: Family) = item.toJson()
    override fun fromJson(o: JSONObject) = Family.of(o)
}

/**
 * What this phone proves by itself who it belongs to, for when its person was signed out in the meantime: that happens to
 * everybody after a while. With it the phone can look for alerts and raise them, and hardly anything else. [told] is null
 * until the server knows the key.
 */
data class PhoneKey(val key: String, val told: Told? = null) {
    /** What the server knows about this phone: the [number] that Google rings at, and the [address] of its ntfy app. */
    data class Told(val number: String?, val address: String?, val at: Long)

    companion object {
        fun new() = PhoneKey(Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(SecureRandom()::nextBytes)))
    }
}

/** Encrypted, like the family. A list of one or none. */
class PhoneStore(vault: Vault, io: CoroutineScope) : VaultList<PhoneKey>(vault, "phone", io) {
    suspend fun keep(phone: PhoneKey?) = change { listOfNotNull(phone) }.join()

    override fun toJson(item: PhoneKey): JSONObject = JSONObject().put("key", item.key).apply {
        item.told?.let { put("told", JSONObject().put("at", it.at).putOpt("number", it.number).putOpt("address", it.address)) }
    }

    override fun fromJson(o: JSONObject) = PhoneKey(o.getString("key"), o.optJSONObject("told")?.let { told ->
        fun text(name: String) = if (told.has(name)) told.getString(name) else null
        PhoneKey.Told(text("number"), text("address"), told.getLong("at"))
    })
}

/** Everything that can go wrong with an account or a family, in words that can be shown as they are. */
enum class Trouble(val words: String) {
    OFFLINE("We couldn’t get through. Check your connection and try again."),
    SIGNED_OUT("Please sign in again."),
    EMAIL("Check the email address."),
    CODE("That code isn’t right. Check it and try again."),
    OLD_CODE("That code has run out. Ask for a new one."),
    TOO_OFTEN("That was a lot of tries. Wait a minute, then try again."),
    INVITE("We don’t know that code. Each one works once, for a week."),
    IN_A_FAMILY("You’re in a family already. Leave that one first."),
    FULL("This family is full."),
    NO_MAIL("We can’t send more codes right now. Use Google instead, or try again later."),
    NO_ROOM("We can’t make new accounts right now. Carry on without one. Only a family needs it."),
    MANY_CODES("Ten codes are open already. Use one of those, or cancel one."),
    NAME("Check the name. It can have up to 30 letters."),
    NOT_ALLOWED("They no longer let guardians change settings."),
    OTHER("That didn’t work. Please try again in a moment."),
}

class FamilyException(val trouble: Trouble, cause: Throwable? = null) : IOException(trouble.name, cause)

/** One look at the server: everything at once, which matters on a slow connection. [invites] is null for a phone that asked with its key. */
data class Seen(val family: Family?, val alerts: List<FamilyAlert> = emptyList(), val invites: List<Invite>? = emptyList())

/** Where families live. An interface, so that the app does not depend on one company, and tests need no server. */
interface FamilyBackend {
    /**
     * The family is null for somebody who is in none. With the key of a [phone], here and below, nobody has to be signed in.
     * Every call throws a [FamilyException] when it fails, and [Trouble.SIGNED_OUT] for a key that the server doesn't know.
     */
    suspend fun see(phone: String? = null): Seen
    suspend fun create(family: String, me: String)
    suspend fun invite(role: Role): Invite
    suspend fun look(code: String): Invitation

    /** [share] is the answer to the question whether guardians may be told. */
    suspend fun join(code: String, me: String, share: Boolean)
    suspend fun leave()
    suspend fun remove(member: Member)

    /** With a [phone]'s key only a no counts. */
    suspend fun share(on: Boolean, phone: String? = null)
    suspend fun cancel(invite: Invite)

    /** The member's yes, with how their settings are now, or their no. With a [phone]'s key only a no counts. */
    suspend fun openSettings(mine: SharedSettings?, phone: String? = null)

    /** The member changed something. Returns the new revision, or null if a guardian was faster than [seen]. */
    suspend fun reportSettings(mine: SharedSettings, seen: Int, phone: String? = null): Int?

    /** Only for guardians, and only for a member who said yes. */
    suspend fun setSettings(member: Member, wanted: SharedSettings)

    /** Tells the guardians. These two are all that it takes, and all that it can take. [at] is a time with an offset. */
    suspend fun raise(kind: RiskKind, at: String, phone: String? = null)

    /** This phone belongs to whoever is [signedIn], or still to the same person. [number] and [address] are how to ring here. */
    suspend fun setPhone(phone: String, signedIn: Boolean, number: String?, address: String?)

    /** Nobody rings here any more, and the key is worth nothing. */
    suspend fun forgetPhone(phone: String)
}
