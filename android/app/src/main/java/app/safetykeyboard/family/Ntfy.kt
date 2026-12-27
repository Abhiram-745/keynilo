package app.safetykeyboard.family

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONException
import org.json.JSONObject

/** One alert as it arrives on a guardian's phone. [line] is the member's name and the time. */
data class Notice(val kind: RiskKind, val line: String) {
    /** The same alert can come twice: at once through the ntfy app, and again when we look by ourselves. */
    val key: Int get() = listOf(kind, line).hashCode()

    val name: String get() = line.substringBeforeLast(" · ")
    val time: String get() = line.substringAfterLast(" · ")

    companion object {
        fun of(alert: FamilyAlert) = Notice(
            alert.kind, "${alert.name} · ${alert.clock ?: Instant.ofEpochMilli(alert.at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))}",
        )

        private val shape = Regex("""[^\n]{1,30} · \d{2}:\d{2}""")

        /** Null for anything that our own server would not have written. Everybody in the family knows the topic, so anybody could post there. */
        fun of(title: String, line: String): Notice? {
            val kind = RiskKind.entries.firstOrNull { it.title == title } ?: return null
            return if (shape.matches(line)) Notice(kind, line) else null
        }

        /** What the ntfy app hands over: the title, and the line under it. */
        fun of(pushed: String): Notice? = of(pushed.substringBefore('\n'), pushed.substringAfter('\n', "").trimEnd())
    }
}

/** Reads what was posted on a topic, https://docs.ntfy.sh/subscribe/api. The server keeps messages for about 12 hours. */
class Ntfy(private val server: String) {
    class Posted(val time: Long, val notice: Notice?)

    /** Everything since [since], in seconds. Oldest first. */
    suspend fun look(topic: String, since: Long): List<Posted> {
        val answer = Web.get("$server/$topic/json?poll=1&since=$since")
        if (!answer.fine) throw FamilyException(if (answer.code == 429) Trouble.TOO_OFTEN else Trouble.OTHER)
        return answer.body.lineSequence().mapNotNull(::read).toList()
    }

    /** True for an address that the ntfy app made on our own server. Alerts are not sent anywhere else. */
    fun isOurs(address: String): Boolean = address.startsWith("$server/up")

    companion object {
        /** One line of the answer. Null for lines that are not messages. */
        internal fun read(line: String): Posted? = try {
            val o = JSONObject(line)
            if (o.optString("event") != "message") null else Posted(o.getLong("time"), Notice.of(o.optString("title"), o.optString("message")))
        } catch (_: JSONException) {
            null
        }
    }
}
