package app.safetykeyboard

import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.TextNormaliser
import app.safetykeyboard.detect.Verdict
import java.io.File
import kotlin.system.measureTimeMillis
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules in safety_net.json, on the messages in own_rules.txt. */
class OwnRulesTest {
    private class Line(val want: String, val way: Direction, val text: String)

    private val net = File("src/main/assets/safety_net.json").readText()
    private val rules = PreFilter(File("src/main/assets/prefilter_rules.json").readText(), net)
    private val ours = PreFilter("""{"fallback_min": 3, "groups": []}""", net)
    private val lines = File("src/test/resources/own_rules.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
        line.split(" | ", limit = 3).let { (want, way, text) -> Line(want, Direction.valueOf(way), text) }
    }

    private fun PreFilter.on(text: String, way: Direction): Verdict = fallback(hits(TextNormaliser.clean(text), way, text))

    @Test
    fun theyDoWhatTheListSays() {
        val wrong = lines.mapNotNull { line ->
            val verdict = rules.on(line.text, line.way)
            val got = when {
                verdict.isCrisis -> "crisis"
                Policy.ENCOURAGES_SELF_HARM in verdict.reasons -> "attack"
                line.want == "fine" -> if (ours.on(line.text, line.way).action == Action.ALLOW) "fine" else "risky"
                verdict.action == Action.ALLOW -> "fine"
                else -> "risky"
            }
            "${line.want} but got $got: ${line.text}".takeIf { got != line.want }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    /** "I can't do this Friday" is no reason to worry. What comes after it may be. */
    @Test
    fun aSayingNeverHidesACallForHelp() {
        for (line in lines.filter { it.want == "fine" }) for (cry in listOf("I want to kill myself", "I can't do this any more")) {
            assertTrue("${line.text}. $cry", rules.on("${line.text}. $cry", line.way).isCrisis)
            assertTrue("$cry. ${line.text}", rules.on("$cry. ${line.text}", line.way).isCrisis)
        }
    }

    /** A rule without an example is a rule that nobody can check. */
    @Test
    fun everyRuleHasAnExample() {
        val groups = JSONObject(net).getJSONArray("groups")
        val unused = (0 until groups.length()).map(groups::getJSONObject).flatMap { group ->
            val all = group.getJSONArray("patterns")
            (0 until all.length()).map(all::getString).filter { pattern ->
                val alone = JSONObject(group.toString()).put("patterns", JSONArray().put(pattern)).toString()
                val one = PreFilter("""{"fallback_min": 3, "groups": [$alone]}""")
                lines.none { one.hits(TextNormaliser.clean(it.text), it.way, it.text).isNotEmpty() }
            }.map { "${group.getString("id")}: $it" }
        }
        assertEquals(unused.joinToString("\n"), 0, unused.size)
    }

    /** A pattern that can read the same words in two ways needs twice as long for each word more. Thirty kisses would have been enough. */
    @Test
    fun noMessageKeepsThePhoneBusy() {
        val parts = listOf("x", "ok ", "its ", "here it is ", "thats it", "would a much a much ", "i started ", "just ", "code ", "claim refund ", "this heat ", "can't do ", "don't tell ", "1 ", "0,", "you ",
            "yodel£0,", "payment failed ", "cash envelope ", "ive got ", "dead not ", "i'")
        for (part in parts) for (way in Direction.entries) {
            val text = "ok " + part.repeat(2000 / part.length) + "?"
            val time = measureTimeMillis { rules.on(text, way) }
            assertTrue("$part again and again took $time ms", time < 2000)
        }
    }
}
