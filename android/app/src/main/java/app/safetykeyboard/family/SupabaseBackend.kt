package app.safetykeyboard.family

import java.time.OffsetDateTime
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Families in Supabase. Each call is a function in the database, which looks at who is asking (supabase/migrations). The [key]
 * is a public one: what somebody may see depends on their own [token].
 */
class SupabaseBackend(
    private val url: String,
    private val key: String,
    private val pause: suspend (Long) -> Unit = ::delay,
    private val token: suspend (fresh: Boolean) -> String,
) : FamilyBackend {
    override suspend fun see(phone: String?): Seen {
        val answer = database("look", phone, *by(phone))
        return read {
            val o = JSONObject(answer)
            Seen(
                if (o.isNull("family")) null else Family.of(o.getJSONObject("family")),
                // A kind that a newer version of the app knows is left out, not shown wrongly.
                o.getJSONArray("alerts").all().mapNotNull {
                    FamilyAlert(RiskKind.of(it.getString("kind")) ?: return@mapNotNull null, it.getString("name"), time(it.getString("at")),
                        time(it.getString("sent_at")), if (it.isNull("clock")) null else it.getString("clock"), it.optString("member").ifEmpty { null })
                },
                if (o.isNull("invites")) null else o.getJSONArray("invites").all().map(::invite),
            )
        }
    }

    override suspend fun create(family: String, me: String) = change("create_family", "family_name" to family, "my_name" to me)

    override suspend fun invite(role: Role): Invite {
        val answer = database("create_invite", null, "invited_as" to role.id, tries = 1)   // twice would be two codes
        return read { invite(JSONObject(answer)) }
    }

    override suspend fun look(code: String): Invitation {
        val answer = database("look_at_invite", null, "invite_code" to code)
        return read {
            val o = JSONObject(answer)
            val guardians = o.getJSONArray("guardians")
            Invitation(o.getString("family"), Role.of(o.getString("role")), (0 until guardians.length()).map(guardians::getString))
        }
    }

    override suspend fun join(code: String, me: String, share: Boolean) = change("join_family", "invite_code" to code, "my_name" to me, "share" to share)
    override suspend fun leave() = change("leave_family")
    override suspend fun remove(member: Member) = change("remove_member", "member" to member.id)

    override suspend fun share(on: Boolean, phone: String?) {
        database("share_alerts", phone, "turned_on" to on, *by(phone))
    }

    override suspend fun setPhone(phone: String, signedIn: Boolean, number: String?, address: String?) {
        database("set_phone", phone.takeUnless { signedIn }, "phone" to phone, "token" to (number ?: JSONObject.NULL), "address" to (address ?: JSONObject.NULL))
    }

    override suspend fun forgetPhone(phone: String) {
        database("forget_phone", phone, "phone" to phone)
    }

    override suspend fun openSettings(mine: SharedSettings?, phone: String?) {
        database("open_settings", phone, "mine" to (mine?.toJson() ?: JSONObject.NULL), *by(phone))
    }

    override suspend fun reportSettings(mine: SharedSettings, seen: Int, phone: String?): Int? =
        database("report_settings", phone, "mine" to mine.toJson(), "seen" to seen, *by(phone), tries = 1).trim().toIntOrNull()   // a second try would find its own first one

    override suspend fun setSettings(member: Member, wanted: SharedSettings) = change("set_settings", "member" to member.id, "wanted" to wanted.toJson())

    override suspend fun cancel(invite: Invite) = change("cancel_invite", "invite_code" to invite.code)

    private fun invite(o: JSONObject) = Invite(o.getString("code"), Role.of(o.getString("role")), time(o.getString("expires_at")))

    override suspend fun raise(kind: RiskKind, at: String, phone: String?) {
        asking(phone, TRIES) { headers ->
            Web.post("$url/functions/v1/alert", headers + listOfNotNull(phone?.let { "X-Phone" to it }), JSONObject().put("kind", kind.id).put("at", at).toString())
        }
    }

    private fun by(phone: String?) = listOfNotNull(phone?.let { "phone" to it }).toTypedArray()

    private suspend fun change(what: String, vararg with: Pair<String, Any>) {
        database(what, null, *with)
    }

    private suspend fun database(what: String, phone: String?, vararg with: Pair<String, Any>, tries: Int = TRIES): String =
        asking(phone, tries) { headers -> Web.post("$url/rest/v1/rpc/$what", headers, JSONObject(with.toMap()).toString()) }

    /**
     * Phones lose their connection in lifts and on trains, and servers have busy moments. So what did not get through is tried
     * again after a breath, as long as somebody would still be waiting. Doing any of it twice does no harm: the database says
     * no to a second family, and [Families] knows what that no means.
     */
    private suspend fun asking(phone: String?, tries: Int, call: suspend (headers: Map<String, String>) -> Web.Answer): String {
        val begin = System.nanoTime()
        var left = tries
        var breath = BREATH_MS
        while (true) {
            left--
            val more = left > 0 && System.nanoTime() - begin < PATIENCE_MS * 1_000_000
            try {
                val answer = once(phone, call)
                if (answer.fine) return answer.body
                if (!more || answer.code !in BUSY) throw FamilyException(trouble(answer))
            } catch (e: FamilyException) {
                if (!more || e.trouble != Trouble.OFFLINE) throw e
            }
            pause(breath)
            breath *= 3
        }
    }

    /** A token lives for a minute, so one that is refused may just be old. */
    private suspend fun once(phone: String?, call: suspend (headers: Map<String, String>) -> Web.Answer): Web.Answer {
        if (phone != null) return call(mapOf("apikey" to key))
        val answer = call(headers(fresh = false))
        return if (answer.code == 401) call(headers(fresh = true)) else answer
    }

    private suspend fun headers(fresh: Boolean) = mapOf("apikey" to key, "Authorization" to "Bearer ${token(fresh)}")

    private fun trouble(answer: Web.Answer): Trouble {
        val why = try {
            JSONObject(answer.body)
        } catch (_: JSONException) {
            JSONObject()
        }
        return when {
            answer.code == 401 || why.optString("message") in listOf("not_signed_in", "phone_unknown") -> Trouble.SIGNED_OUT
            why.optString("message") == "code_unknown" -> Trouble.INVITE
            why.optString("message") == "already_in_a_family" || why.optString("code") == "23505" -> Trouble.IN_A_FAMILY
            why.optString("message") == "family_full" -> Trouble.FULL
            why.optString("message") == "too_many_invites" -> Trouble.MANY_CODES
            answer.code == 429 -> Trouble.TOO_OFTEN
            why.optString("message") == "not_allowed" -> Trouble.NOT_ALLOWED
            why.optString("code") == "23514" -> Trouble.NAME   // the only thing that people type and that has rules
            else -> Trouble.OTHER
        }
    }

    private fun JSONArray.all(): List<JSONObject> = (0 until length()).map(::getJSONObject)

    private fun time(text: String): Long = OffsetDateTime.parse(text).toInstant().toEpochMilli()

    private inline fun <T> read(parse: () -> T): T = try {
        parse()
    } catch (e: JSONException) {
        throw FamilyException(Trouble.OTHER, e)
    } catch (e: java.time.format.DateTimeParseException) {
        throw FamilyException(Trouble.OTHER, e)
    }

    private companion object {
        const val TRIES = 3
        const val BREATH_MS = 700L
        const val PATIENCE_MS = 25_000L

        /** Too much at once, or something in between that is just starting again. */
        val BUSY = setOf(429, 502, 503, 504, 520, 521, 522, 523, 524)
    }
}
