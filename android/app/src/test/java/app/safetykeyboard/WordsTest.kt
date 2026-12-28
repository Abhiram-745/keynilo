package app.safetykeyboard

import org.junit.Assert.assertNull
import app.safetykeyboard.ui.screens.named
import app.safetykeyboard.data.Person
import app.safetykeyboard.data.Audience
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.data.Settings
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.TextNormaliser
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.keyboard.KeyboardState
import app.safetykeyboard.keyboard.Layer
import app.safetykeyboard.keyboard.Shift
import app.safetykeyboard.ui.protection
import app.safetykeyboard.ui.screens.Protection
import app.safetykeyboard.ui.screens.SetupStatus
import app.safetykeyboard.ui.screens.ago
import app.safetykeyboard.ui.screens.isPhoneNumber
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** From a verdict to what people read, and the small rules behind the screens. No Android needed. */
class WordsTest {
    private val rules = PreFilter(File("src/main/assets/prefilter_rules.json").readText(), File("src/main/assets/safety_net.json").readText())
    private fun verdict(label: Label, vararg reasons: String) = Verdict(label, .95, reasons.toList(), Action.BLOCK_AND_PAUSE, Source.MODEL)
    private fun marked(text: String) = rules.highlights(text).map { text.substring(it) }

    @Test
    fun everyReasonTheModelCanGiveHasWords() {
        val grammar = File("src/main/assets/safety.gbnf").readText()
        val schema = File("../../docs/schema.md").readText()
        val known = Explain.REASONS.keys
        assertTrue(known.size >= 20)
        for (reason in known) assertTrue("$reason is not in schema.md", reason in schema)
        // The risky reasons are the four lines of the grammar that are named after the kinds of risk.
        val inGrammar = grammar.lines().filter { Regex("(urgency|money|identity|harm) +::=.*").matches(it) }
            .flatMap { line -> Regex("\"([^\"]+)\"").findAll(line).map { it.groupValues[1] } }.toSet()
        assertEquals(inGrammar, known)
    }

    @Test
    fun everyRuleHasWordsToo() {
        fun reasons(file: String) = org.json.JSONObject(File("src/main/assets/$file").readText()).getJSONArray("groups")
            .let { all -> (0 until all.length()).mapNotNull { all.getJSONObject(it).opt("reason") as? String }.toSet() }
        assertEquals("the shared rules use the model's reasons", emptySet<String>(), reasons("prefilter_rules.json") - Explain.REASONS.keys)
        assertEquals("ours may add a few, and each has words", Explain.OURS.keys, reasons("safety_net.json") + reasons("age_rules.json") - Explain.REASONS.keys)
    }

    @Test
    fun wordsStayShortAndKind() {
        for ((id, r) in Explain.REASONS + Explain.OURS + Explain.LINK_REASONS) {
            assertTrue("$id: title is too long", r.title.length <= 34)
            assertTrue("$id: body is too long", r.body.length <= 90)
            assertFalse("$id blames someone", Regex("""\b(you should have|careless|stupid|obviously)\b""").containsMatchIn(r.body.lowercase()))
        }
    }

    @Test
    fun categoriesMatchTheDesign() {
        assertEquals("Money or password ask", Explain.category(Sample.bank.verdict).title)
        assertEquals("Possible scam", Explain.category(Sample.parcel.verdict).title)
        assertEquals("Unkind message", Explain.category(Sample.chat.verdict).title)
        assertEquals("Asks for your bank code", Explain.summary(Sample.bank))
        assertEquals("Asks you to pay through a link", Explain.summary(Sample.parcel))
        assertEquals("From +44 7700 900482 · not in your contacts", Explain.sender(Sample.bank))
        assertEquals("From Year 10 chat", Explain.sender(Sample.chat))
    }

    @Test
    fun crisisAlwaysGetsSupportAndNeverAWarning() {
        val crisis = verdict(Label.HARASSMENT, Policy.MAY_BE_IN_CRISIS)
        for (nudge in listOf(Explain.beforeReply(crisis), Explain.whileTyping(crisis, "i can't do this"))) {
            assertTrue(nudge.support)
            assertTrue(nudge.gentle)
            assertTrue("Samaritans" in nudge.text)
        }
    }

    @Test
    fun theKeyboardNamesWhatIsInTheDraft() {
        val v = verdict(Label.FINANCIAL, "sharing private details")
        assertEquals("Don’t send that code. Your bank will never ask for it.", Explain.whileTyping(v, "OK the code is 48").text)
        assertTrue("PIN" in Explain.whileTyping(v, "my pin is 4821").text)
        assertTrue("password" in Explain.whileTyping(v, "password is hunter2").text)
    }

    @Test
    fun marksThePhraseAndNotTheWholeMessage() {
        assertEquals(listOf("bank account is locked", "Send us the 6-digit code", "lose your money"), marked(Sample.BANK))
        assertEquals(emptyList<String>(), marked("see you at four, bring snacks"))
        val link = "Your parcel is held. Pay £1.99: https://parcel-fee.example/pay today"
        assertTrue(marked(link).toString(), marked(link).any { "https://parcel-fee.example/pay" in it })
        // Curly quotes, emoji and capitals must not move the marks.
        val odd = "😀😀 DON’T TELL ANYONE. Send me the CODE"
        for (m in rules.highlights(odd)) assertTrue(m.last < odd.length)
        assertTrue(marked(odd).toString(), marked(odd).any { it.endsWith("CODE") })
    }

    @Test
    fun cleaningSurvivesOddInput() {
        assertEquals("", TextNormaliser.clean(""))
        assertEquals("", TextNormaliser.clean(" \n\t\u200B "))
        assertTrue(TextNormaliser.clean("a".repeat(50_000)).length < 5_000)
        assertFalse('\u202E' in TextNormaliser.clean("abc\u202Edef"))
        assertTrue("https" !in TextNormaliser.clean("look https://evil.example/x?y=1"))
        TextNormaliser.clean("\uD83D")   // half an emoji
    }

    @Test
    fun saysHowLongAgo() {
        val zone = ZoneId.of("Europe/London")
        fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2025, 5, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
        val now = at(14, 9, 41)
        assertEquals("Just now", ago(now - 20_000, now, zone))
        assertEquals("Just now", ago(now + 60_000, now, zone))   // the clock was changed
        assertEquals("10 min", ago(at(14, 9, 31), now, zone))
        assertEquals("2 hr", ago(at(14, 7, 30), now, zone))
        assertEquals("Yesterday", ago(at(13, 8), now, zone))
        assertEquals("Sunday", ago(at(11, 12), now, zone))
        assertEquals("1 May", ago(at(1, 12), now, zone))
        assertEquals("40 min", ago(at(13, 23, 40), at(14, 0, 20), zone))
    }

    @Test
    fun theHomeCardNeverClaimsTooMuch() {
        val on = SetupStatus(true, true, true)
        fun choices(incoming: Boolean = true, outgoing: Boolean = true, apps: Set<String> = setOf("a"), all: Boolean = true) =
            Settings.Snapshot(true, "", incoming, outgoing, app.safetykeyboard.data.Carefulness.BALANCED, false, apps, 0, false, true, true, true, true, checkAllMessages = all)
        assertEquals(Protection.On, protection(choices(), on))
        assertEquals(Protection.Partly, protection(choices(), on.copy(notifications = false)))
        assertEquals(Protection.Partly, protection(choices(), on.copy(keyboardChosen = false)))
        assertEquals(Protection.Partly, protection(choices(incoming = false), on))
        assertEquals(Protection.Off, protection(choices(false, false), on))
        assertEquals(Protection.On, protection(choices(apps = emptySet(), all = true), on))
        assertEquals(Protection.Off, protection(choices(apps = emptySet(), all = false), on))
        assertEquals(Protection.Unfinished, protection(choices(), SetupStatus(false, false, false)))
        assertEquals("nobody sees the warnings", Protection.Partly, protection(choices(), on.copy(heard = false)))
    }

    @Test
    fun checksPhoneNumbers() {
        for (good in listOf("07700 900123", "+44 7700 900482", "159", "(020) 7946-0000")) assertTrue(good, isPhoneNumber(good))
        for (bad in listOf("", "12", "Mum", "07700 90012x", "tel:999;1")) assertFalse(bad, isPhoneNumber(bad))
    }

    @Test
    fun shiftWorksLikeEveryOtherKeyboard() {
        val k = KeyboardState()
        k.tapShift(1_000)
        assertEquals("A", k.face("a"))
        k.typed("A")
        assertEquals("a", k.face("a"))
        k.tapShift(5_000)
        k.tapShift(5_200)
        assertEquals(Shift.Locked, k.shift)
        k.typed("A")
        k.autoCapital(false)
        assertEquals("A", k.face("a"))
        k.tapShift(9_000)
        assertEquals(Shift.Off, k.shift)
        k.toggleSymbols()
        k.typed("1")
        assertEquals(Layer.Symbols, k.layer)
        k.typed(" ")
        assertEquals(Layer.Letters, k.layer)
        assertTrue(KeyboardState.isDoubleSpace("ok "))
        assertFalse(KeyboardState.isDoubleSpace("ok. "))
        assertFalse(KeyboardState.isDoubleSpace(null))
    }

    /** Read these out to a teenager and to a grandparent. */
    @Test
    fun everyAlertSaysWhatToDoForEveryAge() {
        val kinds = listOf(
            verdict(Label.FINANCIAL, "asks for money"), verdict(Label.IMPERSONATION, "claims a new number"), verdict(Label.IMPERSONATION, "asks to keep a secret"), verdict(Label.IMPERSONATION, "asks for private photos"),
            verdict(Label.URGENCY, "scare tactic"), verdict(Label.HARASSMENT, "insults or bullying"), verdict(Label.HARASSMENT, Policy.BLACKMAIL),
            verdict(Label.HARASSMENT, Policy.ENCOURAGES_SELF_HARM), verdict(Label.HARASSMENT, Policy.MAY_BE_IN_CRISIS),
        )
        for (whose in Audience.entries) for (v in kinds) {
            val advice = Advice.forIncoming(v, whose)
            val about = "$whose ${v.reasons}"
            assertTrue("$about: title", advice.title.length <= 32)
            assertEquals("$about: steps", 3, advice.steps.size)
            for (step in advice.steps) assertTrue("$about: $step", step.split(' ').size <= 12)
            val numbers = advice.help.joinToString { it.text }
            if (whose == Audience.OLDER) assertFalse(about, "Childline" in numbers || "under 18" in numbers)
            if (whose == Audience.YOUNG) assertFalse(about, "Silver" in numbers)
            if (v.needsHelp) assertTrue("$about: somebody to call", advice.help.isNotEmpty())
        }
    }

    @Test
    fun onlyAClearNameIsCalled() {
        fun person(name: String) = Person(name, "Family", "1")
        val people = listOf(person("Sam Shah"), person("Grandad Joe"), person("Grandad Bill"))
        assertEquals("Sam Shah", people.named("sam")?.name)
        assertEquals("Grandad Joe", people.named("Grandad Joe")?.name)
        assertNull("which one?", people.named("Grandad"))
        assertNull(people.named("Priya"))
        assertNull("somebody else with the same first name", people.named("Sam Jones"))
    }
}
