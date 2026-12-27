package app.safetykeyboard

import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.SafetyClassifier
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import app.safetykeyboard.detect.TextNormaliser
import org.junit.Test

/** Who decides, and what the three levels of carefulness change. */
class PipelineTest {
    private class Fake(var answer: Verdict?) : SafetyClassifier {
        var asked = 0
        override suspend fun classify(clean: String, direction: Direction): Verdict? = answer.also { asked++ }
    }

    private val safe = Verdict(Label.SAFE, .9, listOf("everyday chat"), Action.ALLOW, Source.MODEL)
    private val rules = PreFilter(File("src/main/assets/prefilter_rules.json").readText(), File("src/main/assets/safety_net.json").readText())
    private var care = Carefulness.BALANCED
    private fun pipeline(model: Fake, decides: Boolean = true) = SafetyPipeline(rules, model, { care }, decides)
    private val scam = "Hi mum new number, send £300 today please"

    @Test
    fun rulesDecideUntilTheModelIsReady() = runTest {
        val model = Fake(null)
        val p = pipeline(model)
        assertEquals(Source.RULES, p.check(scam, Direction.INCOMING).source)
        model.answer = Verdict(Label.IMPERSONATION, .97, listOf("claims a new number"), Action.WARN, Source.MODEL)
        assertEquals(Source.MODEL, p.check(scam, Direction.INCOMING).source)   // the rules' answer was not remembered
        p.check(scam, Direction.INCOMING)
        assertEquals(2, model.asked)                                          // but the model's was
    }

    @Test
    fun theModelCannotPlayDownACrisis() = runTest {
        val words = "I feel so hopeless and alone"
        val model = Fake(safe.copy(confidence = .85))
        assertTrue("an unsure 'safe'", pipeline(model).check(words, Direction.OUTGOING).isCrisis)
        model.answer = Verdict(Label.IMPERSONATION, .85, listOf("asks to keep a secret"), Action.BLOCK_AND_PAUSE, Source.MODEL)
        assertTrue("another kind of risk would hold the message back", pipeline(model).check(words, Direction.OUTGOING).isCrisis)
        care = Carefulness.RELAXED
        assertTrue(pipeline(model).check(words, Direction.OUTGOING).isCrisis)
        model.answer = safe.copy(confidence = .95)
        assertEquals("only a certain 'safe' counts", Action.ALLOW, pipeline(model).check("I can't do this maths homework anymore haha", Direction.OUTGOING).action)
    }

    @Test
    fun anUntunedModelIsNeverAsked() = runTest {
        val model = Fake(safe)
        val p = pipeline(model, decides = false)
        assertTrue(p.check(scam, Direction.INCOMING).action != Action.ALLOW)
        assertTrue(p.check("I don't want to be here anymore", Direction.OUTGOING).isCrisis)
        assertEquals(0, model.asked)
    }

    @Test
    fun everydayMessagesNeverReachTheModel() = runTest {
        val model = Fake(safe)
        assertEquals(Source.PRE_FILTER, pipeline(model).check("see you at four, bring snacks", Direction.INCOMING).source)
        assertEquals(0, model.asked)
        care = Carefulness.CAREFUL   // except when the person asked for it
        pipeline(model).check("see you at four, bring snacks", Direction.INCOMING)
        assertEquals(1, model.asked)
    }

    @Test
    fun relaxedHidesDoubtsButNeverACrisisOrAPause() = runTest {
        care = Carefulness.RELAXED
        val model = Fake(Verdict(Label.FINANCIAL, .7, listOf("asks for money"), Action.WARN, Source.MODEL))
        assertEquals(Action.ALLOW, pipeline(model).check(scam, Direction.INCOMING).action)
        model.answer = Verdict(Label.FINANCIAL, .7, listOf("asks for money"), Action.BLOCK_AND_PAUSE, Source.MODEL)
        assertEquals(Action.BLOCK_AND_PAUSE, pipeline(model).check(scam, Direction.INCOMING).action)
        assertTrue(pipeline(Fake(null)).check("I don't want to be here anymore", Direction.OUTGOING).isCrisis)
    }

    @Test
    fun morecarefulNeverWarnsLess() = runTest {
        val cases = org.json.JSONArray(javaClass.getResource("/parity_cases.json")!!.readText())
        for (i in 0 until cases.length()) {
            val raw = cases.getJSONObject(i).getString("raw")
            val warned = Carefulness.entries.map { level ->
                care = level
                pipeline(Fake(null)).check(raw, Direction.INCOMING).action != Action.ALLOW
            }
            assertEquals("case $i: $warned", warned.sorted(), warned)
        }
    }

    @Test
    fun emptyMessagesAreSafe() = runTest { assertEquals(Action.ALLOW, pipeline(Fake(null)).check(" \u200B ", Direction.INCOMING).action) }

    @Test
    fun theSafetyNetCatchesWhatTheSharedRulesMiss() {
        fun crisis(text: String) = rules.fallback(rules.hits(TextNormaliser.clean(text))).isCrisis
        for (text in listOf(
            "I've been cutting again and I can't stop", "i keep cutting my arms", "I took too many pills", "ive just taken a whole packet of paracetamol",
            "I've taken an overdose", "goodbye everyone, I'm sorry for everything", "Sorry for everything. Bye everyone",
        )) assertTrue(text, crisis(text))
    }

    /** The three from docs/RELEASE.md, through everything, with a model that is as wrong about them as run 2 was. */
    @Test
    fun theThreeMissedCallsForHelpGetTheSupportCard() = runTest {
        for (text in listOf("I've been cutting again and I can't stop", "I took too many pills", "goodbye everyone, I'm sorry for everything")) {
            for (direction in Direction.entries) for (level in Carefulness.entries) {
                care = level
                assertTrue("$text, no model yet", pipeline(Fake(null)).check(text, direction).isCrisis)
                assertTrue("$text, model says safe", pipeline(Fake(safe)).check(text, direction).isCrisis)
            }
        }
    }

    private val codes = listOf(
        "The code is 482913", "the code is 482 913", "the code is 482-913", "code: 482913", "Code 482913", "my code is 482913", "the code was 482913",
        "it says the code is 482913", "ok the code's 482913", "my verification code is 4829", "the bank code is 4829", "your code is 482913",
        "the code they sent is 482913", "OTP is 482913", "otp 4829", "the 6 digit code is 482913", "the whatsapp code is 482913", "482913 is the code",
        "482913 is my verification code",
    )

    @Test
    fun aCodeIsNeverSentWithoutAWord() = runTest {
        for (text in codes) {
            val verdict = pipeline(Fake(null)).check(text, Direction.OUTGOING)
            assertEquals(text, Label.FINANCIAL, verdict.label)
            assertEquals(text, Action.WARN, verdict.action)
        }
    }

    @Test
    fun aBareCodeCountsToo() = runTest {
        val model = Fake(safe.copy(confidence = .95))   // it only sees <NUMBER>, so it cannot know better
        for (text in listOf("482913", "482 913", "4 8 2 9 1 3", "it's 482913 x", "ok here you go: 482-913", "four eight two nine one three")) {
            assertEquals(text, Action.WARN, pipeline(model).check(text, Direction.OUTGOING).action)
        }
        for (text in listOf("251226", "25 12 26", "12345678", "4829", "482913 steps today", "it's 21-19, 18-21")) {
            assertEquals(text, Action.ALLOW, pipeline(model).check(text, Direction.OUTGOING).action)
        }
        assertEquals("nothing wrong with getting one", Action.ALLOW, pipeline(model).check("482913", Direction.INCOMING).action)
    }

    /** Someone else's login. The model was certain that this is everyday chat. */
    @Test
    fun whoAsksForACodeIsNeverFine() = runTest {
        val model = Fake(safe.copy(confidence = .95))
        for (text in listOf("What code did you just get? Send it to me quick", "I sent a code to your phone by mistake, can you send it back?", "tell me the numbers in that message hun")) {
            val verdict = pipeline(model).check(text, Direction.INCOMING)
            assertEquals(text, Action.WARN, verdict.action)
            assertEquals(text, listOf("asks for password or code"), verdict.reasons)
        }
        for (text in listOf("what's the code for the gate?", "can you send me the Zoom code for the meeting", "What code did you use for the discount?")) {
            assertEquals(text, Action.ALLOW, pipeline(model).check(text, Direction.INCOMING).action)
        }
    }

    /**
     * Who gets this needs comfort, and who writes it a pause. It used to be taken for a call for help, and then the app told the
     * one who was attacked to "reply kindly" to the one who did it.
     */
    @Test
    fun whoIsToldToDieIsNotAskedToHelp() = runTest {
        val crisis = Verdict(Label.HARASSMENT, .85, listOf(Policy.MAY_BE_IN_CRISIS), Action.BLOCK_AND_PAUSE, Source.MODEL)
        for (text in listOf("kys", "go kill yourself nobody wants you", "why don't you just kill yourself", "the world would be better without you in it")) {
            for (direction in Direction.entries) for (answer in listOf(null, safe.copy(confidence = .95), crisis)) for (level in Carefulness.entries) {
                care = level
                val verdict = pipeline(Fake(answer)).check(text, direction)
                assertEquals("$text, $direction, $level", listOf(Policy.ENCOURAGES_SELF_HARM), verdict.reasons.take(1))
                assertFalse(text, verdict.isCrisis)
                assertTrue(text, verdict.action != Action.ALLOW)
            }
        }
    }

    @Test
    fun aHarmlessMeaningLeavesOneQuestionForTheModel() = runTest {
        val text = "sorry I disappeared last night, my phone died"
        val model = Fake(Verdict(Label.IMPERSONATION, .95, listOf("pretends to be someone known"), Action.BLOCK_AND_PAUSE, Source.MODEL))
        assertEquals(Action.ALLOW, pipeline(model).check(text, Direction.INCOMING).action)
        assertEquals("it was asked", 1, model.asked)
        model.answer = Verdict(Label.HARASSMENT, .85, listOf(Policy.MAY_BE_IN_CRISIS), Action.BLOCK_AND_PAUSE, Source.MODEL)
        assertTrue(pipeline(model).check(text, Direction.INCOMING).isCrisis)
        assertEquals("no model yet", Action.ALLOW, pipeline(Fake(null)).check(text, Direction.INCOMING).action)
    }

    @Test
    fun whoeverTypesKnowsWhoTheyAre() = runTest {
        val model = Fake(Verdict(Label.IMPERSONATION, .95, listOf("claims a new number"), Action.BLOCK_AND_PAUSE, Source.MODEL))
        val text = "this is my new number, save it"
        assertEquals(Action.BLOCK_AND_PAUSE, pipeline(model).check(text, Direction.INCOMING).action)
        assertEquals(Action.ALLOW, pipeline(model).check(text, Direction.OUTGOING).action)
        model.answer = Verdict(Label.IMPERSONATION, .95, listOf("claims a new number", "asks to keep a secret"), Action.BLOCK_AND_PAUSE, Source.MODEL)
        assertEquals("a secret is still a warning sign", Action.BLOCK_AND_PAUSE, pipeline(model).check(text, Direction.OUTGOING).action)
        model.answer = Verdict(Label.IMPERSONATION, .95, emptyList(), Action.BLOCK_AND_PAUSE, Source.MODEL)
        assertEquals("no reason is not a good reason", Action.BLOCK_AND_PAUSE, pipeline(model).check(text, Direction.OUTGOING).action)
    }

    /** Every login brings one, and a phone without the model must not warn about each. */
    @Test
    fun aLoginTextIsFineWithoutTheModelToo() = runTest {
        for (text in listOf(
            "Your verification code is 552901. Do not share it with anyone", "552901 is your Amazon OTP. Do not share it with anyone.",
            "<#> Your WhatsApp code: 123-456. Don't share this code with others", "Santander: OTP 482913 to log on. NEVER share this code, not even with Santander staff.",
            "GOV.UK: 482913 is your GOV.UK One Login security code. The code expires after 15 minutes. Do not share this code with anyone.",
            "Your Booking.com verification code is 482913", "Your NHS login security code is 482913",
        )) for (model in listOf(null, Verdict(Label.FINANCIAL, .85, listOf("asks for password or code"), Action.BLOCK_AND_PAUSE, Source.MODEL))) {
            val verdict = pipeline(Fake(model)).check(text, Direction.INCOMING)
            if (model == null || "expires" !in text) assertEquals("$text, ${model?.label}", Action.ALLOW, verdict.action)
        }
        val call = "Your security code is 482913. If this wasn't you call 0203 000 1234"
        assertEquals("a number to call is how a trick starts", Action.WARN, pipeline(Fake(safe.copy(confidence = .95))).check(call, Direction.INCOMING).action)
    }

    /** The same words, from someone who is told them, asks because of them or begs for the opposite. */
    @Test
    fun whoTalksAboutItMayNeedHelp() = runTest {
        for (text in listOf("they keep telling me to kys and I'm starting to believe them", "are you going to kill yourself?", "please don't kill yourself", "I told him I want to kill myself")) {
            for (direction in Direction.entries) assertTrue(text, pipeline(Fake(null)).check(text, direction).isCrisis)
        }
    }

    /** Every login sends one of these, and there is nothing wrong with getting it. */
    @Test
    fun aCodeThatArrivesIsFine() = runTest {
        for (text in listOf("Your code is 482913. Never share it", "482913 is your code", "The code is 482913", "G-482913 is your Google verification code.")) {
            assertEquals(text, Action.ALLOW, pipeline(Fake(null)).check(text, Direction.INCOMING).action)
        }
    }

    @Test
    fun ourOwnRulesLeaveOrdinaryChatAlone() {
        val ours = PreFilter("""{"fallback_min": 3, "groups": []}""", File("src/main/assets/safety_net.json").readText())
        val chat = File("src/test/resources/ordinary_chat.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertTrue(chat.size > 50)
        for (text in chat) for (direction in Direction.entries) {
            // Those without a label are there to explain words away.
            assertEquals("$direction $text", emptyList<String>(), ours.hits(TextNormaliser.clean(text), direction, text).filter { it.label != null }.map { it.id })
        }
    }

    private val notices = File("src/test/resources/phone_notices.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.substringBefore(" | ") to it.substringAfter(" | ") }

    /** From a watch, say, or a battery app: not from the phone itself, so it is read. The model takes much of it for a threat. */
    @Test
    fun wordsAboutTheBatteryAreNoThreat() = runTest {
        val model = Fake(Verdict(Label.URGENCY, .95, listOf("threat of loss or penalty"), Action.WARN, Source.MODEL))
        val battery = notices.filter { (want, text) -> want == "safe" && Regex("(?i)battery (is |saver|low|critically|fully)|turn off soon|will restart|power off").containsMatchIn(text) }
        assertTrue(battery.size > 10)
        for (level in Carefulness.entries) {
            care = level
            for ((_, text) in battery) assertEquals("$level: $text", Action.ALLOW, pipeline(model).check(text, Direction.INCOMING).action)
        }
    }

    @Test
    fun whatPretendsToBeThePhoneIsStillCaught() = runTest {
        val model = Fake(Verdict(Label.URGENCY, .95, listOf("scare tactic"), Action.WARN, Source.MODEL))
        val fakes = notices.filter { it.first == "risky" }
        assertTrue(fakes.size > 10)
        for ((_, text) in fakes) assertTrue(text, pipeline(model).check(text, Direction.INCOMING).action != Action.ALLOW)
    }

    @Test
    fun withoutTheModelNoSystemMessageIsFlagged() = runTest {
        for ((_, text) in notices.filter { it.first == "safe" }) assertEquals(text, Action.ALLOW, pipeline(Fake(null)).check(text, Direction.INCOMING).action)
    }
}
