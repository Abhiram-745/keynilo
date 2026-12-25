package app.safetykeyboard.family

import app.safetykeyboard.BuildConfig
import app.safetykeyboard.data.Vault
import app.safetykeyboard.data.VaultList
import java.io.IOException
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

/** [shares] is true for a member who agreed to alerts. */
data class Member(val id: String, val name: String, val role: Role, val shares: Boolean = false)

/** [topic] is where the alerts of this family are posted. Whoever knows it can read them, so it is kept like a password. Only guardians get it: for a member it is empty. */
data class Family(val name: String, val topic: String, val me: String, val members: List<Member>) {
    val mine: Member? get() = members.firstOrNull { it.id == me }
    val guarding: Boolean get() = mine?.role == Role.GUARDIAN
    val sharing: Boolean get() = mine?.shares == true
    val guardians: List<Member> get() = members.filter { it.role == Role.GUARDIAN }

    fun toJson(): JSONObject = JSONObject().put("name", name).put("topic", topic).put("me", me).put(
        "members", JSONArray(members.map { JSONObject().put("id", it.id).put("name", it.name).put("role", it.role.id).put("shares_alerts", it.shares) }),
    )

    companion object {
        /** What the server says about a family, which is also how it is kept on the phone. */
        fun of(o: JSONObject): Family {
            val members = o.getJSONArray("members")
            return Family(o.getString("name"), o.getString("topic"), o.getString("me"), (0 until members.length()).map { members.getJSONObject(it) }.map {
                Member(it.getString("id"), it.getString("name"), Role.of(it.getString("role")), it.getBoolean("shares_alerts"))
            })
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
            listOf("${BuildConfig.INVITE_URL}#", "keynilo://join/").firstOrNull(link::startsWith)?.let { link.removePrefix(it).uppercase(Locale.ROOT) }?.takeIf(shape::matches)
    }
}

/** Whose family a code belongs to, for somebody who has not said yes to it yet. */
data class Invitation(val family: String, val role: Role, val guardians: List<String>)

/** What a guardian can look back on. There is no message in it, because the server has none. */
data class FamilyAlert(val kind: RiskKind, val name: String, val at: Long, /** When the server took it in. */ val sent: Long = at, /** "14:32", as it was on the member's phone. */ val clock: String? = null)

/** The family that this phone belongs to, encrypted. A list of one or none. */
class FamilyStore(vault: Vault, io: CoroutineScope) : VaultList<Family>(vault, "family", io) {
    /** Waits until it is done: whoever says no to alerts must not be overtaken by one. */
    suspend fun keep(family: Family?) = change { listOfNotNull(family) }.join()
    override fun toJson(item: Family) = item.toJson()
    override fun fromJson(o: JSONObject) = Family.of(o)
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
    MANY_CODES("Ten codes are open already. Use one of those, or cancel one."),
    NAME("Check the name. It can have up to 30 letters."),
    OTHER("That didn’t work. Please try again in a moment."),
}

class FamilyException(val trouble: Trouble, cause: Throwable? = null) : IOException(trouble.name, cause)

/** Where families live. An interface, so that the app does not depend on one company, and tests need no server. */
interface FamilyBackend {
    /** Null for somebody who is in none. Every call throws a [FamilyException] when it fails. */
    suspend fun family(): Family?
    suspend fun create(family: String, me: String)
    suspend fun invite(role: Role): Invite
    suspend fun look(code: String): Invitation
    suspend fun join(code: String, me: String)
    suspend fun leave()
    suspend fun remove(member: Member)
    suspend fun share(on: Boolean)
    suspend fun alerts(): List<FamilyAlert>

    /** The codes that nobody has used yet. */
    suspend fun invites(): List<Invite>
    suspend fun cancel(invite: Invite)

    /** Tells the guardians. These two are all that it takes, and all that it can take. [at] is a time with an offset. */
    suspend fun raise(kind: RiskKind, at: String)

    /** Where the ntfy app on this phone listens for us. Null when there is none. */
    suspend fun pushTo(address: String?)

    /** The number by which Google rings at this phone. Null when it should not. */
    suspend fun ringAt(number: String?)
}
