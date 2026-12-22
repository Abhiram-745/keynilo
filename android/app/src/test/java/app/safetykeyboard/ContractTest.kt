package app.safetykeyboard

import app.safetykeyboard.advice.Advice
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.SafetyContract
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.TextNormaliser
import app.safetykeyboard.detect.Verdict
import java.io.File
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks that the phone and the Python scripts agree. Run with: ./gradlew testDebugUnitTest */
class ContractTest {
    private val rules = PreFilter(File("src/main/assets/prefilter_rules.json").readText())

    @Test
    fun promptMatchesSchema() {
        val schema = File("../../docs/schema.md")
        val prompt = schema.readText().substringAfter("SYSTEM_PROMPT_START -->").substringAfter("```text\n").substringBefore("\n```")
        assertEquals(prompt.trim(), SafetyContract.SYSTEM_PROMPT)
    }

    @Test
    fun cleaningAndRulesMatchPython() {
        val cases = JSONArray(javaClass.getResource("/parity_cases.json")!!.readText())
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val clean = TextNormaliser.clean(case.getString("raw"))
            assertEquals("cleaning, case $i", case.getString("clean"), clean)
            assertEquals("disguises, case $i", case.getString("undone"), PreFilter.matchForms(clean).second)
            val expected = case.getJSONArray("hits").let { h -> (0 until h.length()).map { h.getString(it) } }
            assertEquals("rules, case $i: $clean", expected, rules.hits(clean).map { it.id })
        }
    }

    @Test
    fun parserIsStrict() {
        val good = """{"label":"financial_or_credential_ask","confidence":0.95,"reasons":["asks for money"],"action":"block_and_pause"}"""
        assertEquals(Label.FINANCIAL, SafetyContract.parse(good)!!.label)
        assertNull(SafetyContract.parse("sure! $good".removeSuffix("}")))
        assertNull(SafetyContract.parse(good.replace("0.95", "7")))
        assertNull(SafetyContract.parse(good.replace("block_and_pause", "allow")))
        assertNull(SafetyContract.parse(good.replace("financial_or_credential_ask", "other")))
    }

    @Test
    fun actionIsNeverMoreRelaxedThanTheTable() {
        val soft = """{"label":"financial_or_credential_ask","confidence":0.95,"reasons":["asks for money"],"action":"warn"}"""
        assertEquals(Action.BLOCK_AND_PAUSE, SafetyContract.parse(soft)!!.action)
        assertEquals(Action.WARN, Policy.actionFor(Label.URGENCY, 0.95, listOf("scare tactic")))
        assertEquals(Action.ALLOW, Policy.actionFor(Label.SAFE, 0.1, listOf("everyday chat")))
    }

    @Test
    fun rulesAloneStillWarn() {
        val v = rules.fallback(rules.hits(TextNormaliser.clean("Hi mum new number, send £300 today please")))
        assertEquals(Source.RULES, v.source)
        assertTrue(v.action != Action.ALLOW)
        assertEquals(Action.WARN, rules.fallback(rules.hits(TextNormaliser.clean("ok my pin is 4821"))).action)
        assertEquals(Action.ALLOW, rules.fallback(rules.hits(TextNormaliser.clean("see you at four, bring snacks"))).action)
    }

    @Test
    fun adviceFitsTheRisk() {
        fun advice(label: Label, reason: String) =
            Advice.forIncoming(Verdict(label, 0.95, listOf(reason), Action.BLOCK_AND_PAUSE, Source.MODEL))
        assertTrue(Policy.HIDING.all { r -> advice(Label.IMPERSONATION, r).help.any { "0800 1111" in it.text } })
        assertTrue("not your fault" in advice(Label.HARASSMENT, Policy.BLACKMAIL).title)
        assertTrue(advice(Label.FINANCIAL, "asks for bank details").help.any { "159" in it.text })
    }

    @Test
    fun crisisIsRecognisedAndNeverLooksLikeABlock() {
        val v = rules.fallback(rules.hits(TextNormaliser.clean("I don't want to be here anymore")))
        assertTrue(v.isCrisis)
        assertTrue(Advice.forOutgoing(v).calm)
        assertTrue(Advice.forOutgoing(v).help.first().text.contains("116 123"))
        assertFalse(Advice.forOutgoing(v).summary.contains("cannot"))
    }
}
