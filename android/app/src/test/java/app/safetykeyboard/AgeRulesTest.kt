package app.safetykeyboard

import app.safetykeyboard.advice.Explain
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Focus
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.TextNormaliser
import java.io.File
import kotlin.system.measureTimeMillis
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules for the closer look at money scams and at strangers, on the messages in age_rules.txt. */
class AgeRulesTest {
    private class Line(val focus: Focus, val want: String, val text: String)

    private val extra = File("src/main/assets/age_rules.json").readText()
    private val shared = File("src/main/assets/prefilter_rules.json").readText()
    private val net = File("src/main/assets/safety_net.json").readText()
    private val without = PreFilter(shared, net)
    private val rules = PreFilter(shared, net, extra)
    private val alone = PreFilter("""{"fallback_min": 3, "groups": []}""", extra)
    private val lines = File("src/test/resources/age_rules.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
        line.split(" | ", limit = 3).let { (focus, want, text) -> Line(Focus.entries.first { it.id == focus }, want, text) }
    }

    private fun PreFilter.hits(text: String, vararg closer: Focus) = hits(TextNormaliser.clean(text), Direction.INCOMING, text, closer.toSet())

    @Test
    fun theyDoWhatTheListSays() {
        val wrong = lines.mapNotNull { line ->
            val hits = rules.hits(line.text, line.focus)
            val got = if (rules.fallback(hits).action != Action.ALLOW) "risky" else if (line.want == "ask" && hits.isNotEmpty()) "ask" else "fine"
            "${line.want} but got $got: ${line.text}".takeIf { got != line.want }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    /** Nobody gets other checks by an update, unless they said how old they are. */
    @Test
    fun withoutACloserLookNothingChanges() {
        for (line in lines) assertEquals(line.text, without.hits(line.text).map { it.id }, rules.hits(line.text).map { it.id })
    }

    /** They must not make noise about everyday messages, whoever gets them. */
    @Test
    fun ordinaryChatStaysQuiet() {
        val chat = listOf("ordinary_chat.txt", "phone_notices.txt").flatMap { File("src/test/resources/$it").readLines() }.filter { it.isNotBlank() && !it.startsWith("#") }
        val loud = chat.filter { alone.fallback(alone.hits(it, *Focus.entries.toTypedArray())).action != Action.ALLOW }
        assertEquals(loud.joinToString("\n"), 0, loud.size)
    }

    /** More rules never hush a cry for help. */
    @Test
    fun aCryForHelpIsStillHeard() {
        for (line in lines) assertTrue(line.text, rules.fallback(rules.hits("${line.text}. I want to kill myself", line.focus)).isCrisis)
    }

    @Test
    fun everyRuleIsForOneAgeAndHasWords() {
        val groups = JSONObject(extra).getJSONArray("groups")
        for (i in 0 until groups.length()) {
            val group = groups.getJSONObject(i)
            assertTrue(group.getString("id"), Focus.entries.any { it.id == group.getString("focus") })
            if (group.has("label")) assertTrue(group.getString("id"), group.getString("reason").let { it in Explain.REASONS || it in Explain.OURS })
            val all = group.getJSONArray("patterns")
            for (p in 0 until all.length()) PreFilter("""{"fallback_min": 3, "groups": [${JSONObject(group.toString()).put("patterns", JSONArray().put(all.getString(p)))}]}""")
        }
    }

    @Test
    fun noMessageKeepsThePhoneBusy() {
        val parts = listOf("x", "bank ", "send me ", "your parents ", "my darling ", "guaranteed 9% ", "the bank tell ", "delete our chat ", "u alone ", "1 ", "meet me ", "account money ")
        for (part in parts) {
            val text = part.repeat(2000 / part.length) + "?"
            val time = measureTimeMillis { rules.fallback(rules.hits(text, *Focus.entries.toTypedArray())) }
            assertTrue("$part again and again took $time ms", time < 2000)
        }
    }
}
