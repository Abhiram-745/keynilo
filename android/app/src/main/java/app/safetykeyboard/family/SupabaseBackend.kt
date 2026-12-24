package app.safetykeyboard.family

import java.time.OffsetDateTime
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Families in Supabase. Each call is a function in the database, which looks at who is asking (supabase/migrations). The [key]
 * is a public one: what somebody may see depends on their own [token].
 */
class SupabaseBackend(private val url: String, private val key: String, private val token: suspend (fresh: Boolean) -> String) : FamilyBackend {
    override suspend fun family(): Family? = database("my_family").takeIf { it != "null" }?.let { read { Family.of(JSONObject(it)) } }
    override suspend fun create(family: String, me: String) = change("create_family", "family_name" to family, "my_name" to me)

    override suspend fun invite(role: Role): Invite {
        val answer = database("create_invite", "invited_as" to role.id)
        return read { invite(JSONObject(answer)) }
    }

    override suspend fun look(code: String): Invitation {
        val answer = database("look_at_invite", "invite_code" to code)
        return read {
            val o = JSONObject(answer)
            val guardians = o.getJSONArray("guardians")
            Invitation(o.getString("family"), Role.of(o.getString("role")), (0 until guardians.length()).map(guardians::getString))
        }
    }

    override suspend fun join(code: String, me: String) = change("join_family", "invite_code" to code, "my_name" to me)
    override suspend fun leave() = change("leave_family")
    override suspend fun remove(member: Member) = change("remove_member", "member" to member.id)
    override suspend fun share(on: Boolean) = change("share_alerts", "turned_on" to on)
    override suspend fun pushTo(address: String?) = change("set_push_address", "address" to (address ?: JSONObject.NULL))
    override suspend fun ringAt(number: String?) = change("set_push_token", "token" to (number ?: JSONObject.NULL))

    override suspend fun alerts(): List<FamilyAlert> {
        val answer = asking { headers -> Web.get("$url/rest/v1/alerts?select=*,members(name)&order=at.desc&limit=$MOST_ALERTS", headers) }
        return read {
            val all = JSONArray(answer)
            (0 until all.length()).map(all::getJSONObject).mapNotNull {
                // A kind that a newer version of the app knows is left out, not shown wrongly.
                FamilyAlert(RiskKind.of(it.getString("kind")) ?: return@mapNotNull null, it.getJSONObject("members").getString("name"), time(it.getString("at")),
                    time(it.getString("sent_at")), if (it.isNull("clock")) null else it.getString("clock"))
            }
        }
    }

    override suspend fun invites(): List<Invite> {
        val answer = asking { headers -> Web.get("$url/rest/v1/invites?select=code,role,expires_at&expires_at=gt.now()&order=expires_at.desc", headers) }
        return read { JSONArray(answer).let { all -> (0 until all.length()).map { invite(all.getJSONObject(it)) } } }
    }

    override suspend fun cancel(invite: Invite) = change("cancel_invite", "invite_code" to invite.code)

    private fun invite(o: JSONObject) = Invite(o.getString("code"), Role.of(o.getString("role")), time(o.getString("expires_at")))

    override suspend fun raise(kind: RiskKind, at: String) {
        asking { headers -> Web.post("$url/functions/v1/alert", headers, JSONObject().put("kind", kind.id).put("at", at).toString()) }
    }

    private suspend fun change(what: String, vararg with: Pair<String, Any>) {
        database(what, *with)
    }

    private suspend fun database(what: String, vararg with: Pair<String, Any>): String =
        asking { headers -> Web.post("$url/rest/v1/rpc/$what", headers, JSONObject(with.toMap()).toString()) }

    /** A token lives for a minute, so one that is refused may just be old. */
    private suspend fun asking(call: suspend (headers: Map<String, String>) -> Web.Answer): String {
        var answer = call(headers(fresh = false))
        if (answer.code == 401) answer = call(headers(fresh = true))
        if (answer.fine) return answer.body
        throw FamilyException(trouble(answer))
    }

    private suspend fun headers(fresh: Boolean) = mapOf("apikey" to key, "Authorization" to "Bearer ${token(fresh)}")

    private fun trouble(answer: Web.Answer): Trouble {
        val why = try {
            JSONObject(answer.body)
        } catch (_: JSONException) {
            JSONObject()
        }
        return when {
            answer.code == 401 || why.optString("message") == "not_signed_in" -> Trouble.SIGNED_OUT
            why.optString("message") == "code_unknown" -> Trouble.INVITE
            why.optString("message") == "already_in_a_family" || why.optString("code") == "23505" -> Trouble.IN_A_FAMILY
            why.optString("message") == "family_full" -> Trouble.FULL
            why.optString("message") == "too_many_invites" -> Trouble.MANY_CODES
            why.optString("code") == "23514" -> Trouble.NAME   // the only thing that people type and that has rules
            else -> Trouble.OTHER
        }
    }

    private fun time(text: String): Long = OffsetDateTime.parse(text).toInstant().toEpochMilli()

    private inline fun <T> read(parse: () -> T): T = try {
        parse()
    } catch (e: JSONException) {
        throw FamilyException(Trouble.OTHER, e)
    } catch (e: java.time.format.DateTimeParseException) {
        throw FamilyException(Trouble.OTHER, e)
    }

    private companion object {
        const val MOST_ALERTS = 30
    }
}
