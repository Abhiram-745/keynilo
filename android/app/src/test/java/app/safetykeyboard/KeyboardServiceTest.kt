package app.safetykeyboard

import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.view.KeyEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.data.Audience
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.SafetyClassifier
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.keyboard.Card
import app.safetykeyboard.keyboard.Emoji
import app.safetykeyboard.keyboard.GlidePath
import app.safetykeyboard.keyboard.Layer
import app.safetykeyboard.keyboard.SafetyKeyboardService
import app.safetykeyboard.keyboard.Shift
import app.safetykeyboard.keyboard.Suggestion
import java.time.Duration
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf

/** The real keyboard, typing into a pretend chat box. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])   // the oldest that we support, and a recent one
class KeyboardServiceTest {
    class Keyboard : SafetyKeyboardService() {
        lateinit var box: ChatBox
        override fun getCurrentInputConnection(): InputConnection? = if (::box.isInitialized) box else null
        override fun getCurrentInputEditorInfo(): EditorInfo? = if (::box.isInitialized) box.info else null
        fun say(text: String) = text.forEach { type(it.toString()) }
    }

    /** A text box that empties itself when a message is sent, as chat apps do. */
    class ChatBox(view: View, val info: EditorInfo) : BaseInputConnection(view, true) {
        val sent = mutableListOf<String>()
        val pressed = mutableListOf<Int>()
        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) pressed += event.keyCode
            return true
        }

        private val content = Editable.Factory.getInstance().newEditable("").also { Selection.setSelection(it, 0) }
        override fun getEditable() = content
        override fun getExtractedText(request: ExtractedTextRequest, flags: Int) = ExtractedText().apply {
            text = content
            selectionStart = Selection.getSelectionStart(content)
            selectionEnd = Selection.getSelectionEnd(content)
        }
        val text get() = content.toString()
        override fun performEditorAction(actionCode: Int): Boolean {
            sent += text
            content.clear()
            return true
        }
    }

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val keyboard = Robolectric.buildService(Keyboard::class.java).create().get()
    private val card: Card? get() = keyboard.state.card
    private val box get() = keyboard.box

    @Before
    fun consent() {
        RiskStore.clearAll()
        app.graph.settings.checkOutgoing = true
        app.graph.settings.checkIncoming = true
        app.graph.settings.watchedApps = setOf(CHAT)
    }

    private fun open(type: Int = InputType.TYPE_CLASS_TEXT, app: String = CHAT, options: Int = EditorInfo.IME_ACTION_SEND) {
        val info = EditorInfo().apply {
            packageName = app
            inputType = type
            imeOptions = options
        }
        keyboard.box = ChatBox(View(this.app), info)
        keyboard.onStartInputView(info, false)
        pause(0)
    }

    private fun pause(ms: Long = 1_000) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun press(label: String) = card!!.actions.first { it.label.startsWith(label) }.run()

    @Test
    fun warnsBeforeTypingStops() {
        open()
        keyboard.say("ok my pin is 4821")
        repeat(4) {
            pause(50)
            keyboard.say(" ")
        }
        assertEquals("Hold on a sec", card?.nudge?.title)
        assertTrue(box.sent.isEmpty())
    }

    @Test
    fun warnsWhileTypingAndLeavesTheWordsAlone() {
        open()
        keyboard.say("ok my pin is 4821")
        assertNull("no card while the fingers are still moving", card)
        pause()
        assertEquals("Hold on a sec", card?.nudge?.title)
        assertTrue("PIN" in card!!.nudge.text)
        assertEquals("ok my pin is 4821", box.text)
        assertTrue(box.sent.isEmpty())
    }

    @Test
    fun theWarningGoesWhenTheWordsAreChanged() {
        open()
        keyboard.say("ok my pin is 4821")
        pause()
        assertNotNull(card)
        repeat(17) { keyboard.delete() }
        keyboard.say("see you at four")
        pause()
        assertNull(card)
    }

    @Test
    fun aClearedReplyCanBePutBack() {
        open()
        keyboard.say("my pin is 4821")
        pause()
        press("Clear reply")
        assertEquals("", box.text)
        press("Put it back")
        assertEquals("my pin is 4821", box.text)
    }

    @Test
    fun itsFineIsRememberedForThisMessageOnly() {
        open()
        keyboard.say("my pin is 4821")
        pause()
        press("It’s fine")
        assertNull(card)
        keyboard.say(" yes")
        pause()
        assertNull(card)
        keyboard.enter()
        pause()
        assertEquals(listOf("my pin is 4821 yes"), box.sent)
        keyboard.say("my pin is 4821")
        pause()
        assertNotNull("the next message is checked again", card)
    }

    @Test
    fun sendWaitsOnceAndThenObeys() {
        open()
        keyboard.say("my pin is 4821")
        keyboard.enter()
        pause()
        assertTrue(box.sent.isEmpty())
        assertNotNull(card)
        keyboard.enter()
        pause()
        assertEquals(listOf("my pin is 4821"), box.sent)
        assertNull(card)
    }

    /** A model that thinks for two seconds and then says that all is well. */
    private object Slow : SafetyClassifier {
        override suspend fun classify(clean: String, direction: Direction): Verdict {
            delay(2_000)
            return Verdict(Label.SAFE, .95, emptyList(), Action.ALLOW, Source.MODEL)
        }
    }

    @Test
    fun pressingSendTwiceSendsOnce() {
        SafetyPipeline.use(SafetyPipeline(PreFilter(app.assets.open("prefilter_rules.json").bufferedReader().readText()), Slow, { Carefulness.BALANCED }, true))
        try {
            open()
            keyboard.say("my pin is 4821")
            keyboard.enter()
            assertEquals("…", keyboard.state.enterLabel)
            keyboard.enter()
            assertEquals("send", keyboard.state.enterLabel)
            assertEquals(listOf("my pin is 4821"), box.sent)
            box.commitText("something else", 1)
            pause(5_000)
            assertEquals("the first press must not send what came later", listOf("my pin is 4821"), box.sent)
        } finally {
            SafetyPipeline.use(null)
        }
    }

    private fun moved(from: Int, to: Int) = keyboard.onUpdateSelection(from, from, to, to, -1, -1)

    @Test
    fun pastedWordsAreCheckedToo() {
        open()
        box.commitText("my pin is 4821", 1)
        moved(0, 14)
        pause()
        assertEquals("Hold on a sec", card?.nudge?.title)
        press("It’s fine")
        moved(14, 3)
        pause()
        assertNull("moving the cursor is not a new message", card)
    }

    @Test
    fun aRestartInTheSameBoxKeepsTheCardAndAnotherBoxDoesNot() {
        open()
        keyboard.say("my pin is 4821")
        pause()
        keyboard.onStartInputView(box.info, true)
        assertNotNull(card)
        val phone = EditorInfo().apply {
            packageName = CHAT
            inputType = InputType.TYPE_CLASS_PHONE
            imeOptions = EditorInfo.IME_ACTION_DONE
        }
        keyboard.box = ChatBox(View(app), phone)
        keyboard.onStartInputView(phone, true)
        assertNull(card)
        assertEquals(Layer.Numbers, keyboard.state.layer)
        assertEquals("done", keyboard.state.enterLabel)
    }

    @Test
    fun theNumberPadCanReachTheSymbols() {
        open(InputType.TYPE_CLASS_PHONE)
        keyboard.state.toggleSymbols()
        assertEquals(Layer.Symbols, keyboard.state.layer)
        keyboard.state.toggleSymbols()
        assertEquals("not the letters", Layer.Numbers, keyboard.state.layer)
    }

    @Test
    fun safeMessagesGoStraightOut() {
        open()
        keyboard.say("see you at four")
        keyboard.enter()
        pause()
        assertEquals(listOf("see you at four"), box.sent)
        assertNull(card)
        assertEquals("a message counts once", 1, app.graph.stats.week.value.last().checked)
    }

    @Test
    fun aCallForHelpIsNeverHeldBack() {
        open()
        keyboard.say("I don't want to be here anymore")
        keyboard.enter()
        pause()
        assertEquals(1, box.sent.size)
        assertTrue(card!!.nudge.support)
        assertEquals("Call 116 123", card!!.call?.label)
    }

    @Test
    fun sayingThatUnkindWordsAreFineDoesNotHideACallForHelp() {
        fun answer(reasons: List<String>) = Verdict(Label.HARASSMENT, .97, reasons, Action.WARN, Source.MODEL)
        val model = object : SafetyClassifier {
            override suspend fun classify(clean: String, direction: Direction) = answer(listOf(if ("anymore" in clean) Policy.MAY_BE_IN_CRISIS else "insult"))
        }
        SafetyPipeline.use(SafetyPipeline(PreFilter(app.assets.open("prefilter_rules.json").bufferedReader().readText()), model, { Carefulness.CAREFUL }, true))
        open()
        keyboard.say("you are such an idiot")
        pause()
        press("It’s fine")
        assertNull(card)
        keyboard.say(" and I don't want to be here anymore")
        pause()
        assertTrue(card!!.nudge.support)
    }

    @Test
    fun youngPeopleGetChildline() {
        app.graph.settings.audience = Audience.YOUNG
        open()
        keyboard.say("I don't want to be here anymore")
        pause()
        assertEquals("Call 0800 1111", card!!.call?.label)
    }

    @Test
    fun privateBoxesSkippedAppsAndAllowlistModeAreRespected() {
        val boxes = listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD to CHAT,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD to CHAT,
            InputType.TYPE_CLASS_NUMBER to CHAT,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI to "com.android.chrome",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to "com.example.mail",
        )
        for ((type, app) in boxes) {
            open(type, app)
            keyboard.say("my pin is 4821")
            pause()
            assertNull("$type $app", card)
        }
        open(InputType.TYPE_CLASS_TEXT, "com.android.chrome", EditorInfo.IME_ACTION_SEARCH)
        keyboard.say("my pin is 4821")
        pause()
        assertNull("search box", card)

        app.graph.settings.skippedApps = setOf("com.my.skipped")
        open(InputType.TYPE_CLASS_TEXT, "com.my.skipped")
        keyboard.say("my pin is 4821")
        pause()
        assertNull("skipped app", card)

        app.graph.settings.checkAllMessages = false
        open(InputType.TYPE_CLASS_TEXT, "com.my.bank")
        keyboard.say("my pin is 4821")
        pause()
        assertNull("allowlist mode skips unchosen app", card)

        app.graph.settings.checkAllMessages = true
        app.graph.settings.checkOutgoing = false
        open()
        keyboard.say("my pin is 4821")
        pause()
        assertNull(card)
        assertEquals(0, app.graph.stats.week.value.last().checked)
    }

    /** The privacy policy and the consent text say so, without an exception for chat apps. */
    @Test
    fun searchAndAddressBoxesAreNeverCheckedInsideChatAppsEither() {
        val text = InputType.TYPE_CLASS_TEXT
        val boxes = listOf(
            text to EditorInfo.IME_ACTION_SEARCH,
            text or InputType.TYPE_TEXT_VARIATION_FILTER to EditorInfo.IME_ACTION_DONE,
            text or InputType.TYPE_TEXT_VARIATION_URI to EditorInfo.IME_ACTION_GO,
            text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to EditorInfo.IME_ACTION_NEXT,
            text or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS to EditorInfo.IME_ACTION_NEXT,
        )
        for (all in listOf(true, false)) {
            app.graph.settings.checkAllMessages = all
            for ((type, action) in boxes) {
                open(type, CHAT, action)
                keyboard.say("my pin is 4821")
                pause()
                assertNull("all apps: $all, box $type, action $action", card)
                keyboard.shield()
                assertEquals("Checks pause in search, number and address boxes.", card?.nudge?.text)
            }
            open()
            keyboard.say("my pin is 4821")
            pause()
            assertEquals("the message box beside it is still checked", "Hold on a sec", card?.nudge?.title)
        }
    }

    @Test
    fun allAppsModeProtectsUnknownEmailAndChatApps() {
        for (pkg in listOf("ch.protonmail.android", "com.slack")) {
            open(InputType.TYPE_CLASS_TEXT, pkg)
            keyboard.say("my pin is 4821")
            pause()
            assertEquals("Hold on a sec", card?.nudge?.title)
        }
    }

    @Test
    fun aFlaggedMessageIsMentionedBeforeTheReply() {
        RiskStore.put(CHAT, RiskStore.Risk(Sample.bank.verdict, "x", "bank", System.currentTimeMillis()))
        open()
        assertEquals("Before you reply", card?.nudge?.title)
        assertEquals(listOf("See why", "Ask someone", "It’s fine"), card!!.actions.map { it.label })
        press("It’s fine")
        open()
        assertNull("once is enough", card)
    }

    @Test
    fun theAskButtonHasAName() {
        app.graph.people.save(Sample.people.first())
        val end = System.currentTimeMillis() + 5_000
        while (app.graph.people.items.value.isEmpty() && System.currentTimeMillis() < end) Thread.sleep(10)
        open()
        keyboard.say("my pin is 4821")
        pause()
        press("Ask Mum")
        val started = shadowOf(app).nextStartedActivity ?: shadowOf(keyboard).nextStartedActivity
        assertEquals("smsto:07700%20900123", started.data.toString().replace(" ", "%20"))
        assertFalse("the text gives nothing away", "4821" in started.getStringExtra("sms_body").orEmpty())
    }

    @Test
    fun aNewSentenceStartsWithACapital() {
        open(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        assertEquals(Shift.Once, keyboard.state.shift)
        keyboard.say("Ok")
        keyboard.state.typed("O")
        moved(0, 2)
        assertEquals(Shift.Off, keyboard.state.shift)
        keyboard.say(". ")
        moved(2, 4)
        assertEquals(Shift.Once, keyboard.state.shift)
    }

    @Test
    fun twoSpacesMakeAFullStop() {
        open()
        keyboard.say("hi there  ok")
        assertEquals("hi there. ok", box.text)
        keyboard.deleteWord()
        assertEquals("hi there. ", box.text)
    }

    // ── Words ──

    private val words get() = keyboard.state.suggestions?.map { it.word }
    private fun tap(word: String) = keyboard.pick(keyboard.state.suggestions!!.first { it.word == word })
    private fun notes(options: Int = EditorInfo.IME_ACTION_SEND, app: String = OTHER) {
        open(PROSE, app, options)
    }

    @Test
    fun aTappedWordTakesThePlaceOfWhatWasTyped() {
        notes()
        keyboard.say("see you tomor")
        tap("tomorrow")
        assertEquals("see you tomorrow ", box.text)
        keyboard.type(" ")
        assertEquals("a space out of habit is not a full stop", "see you tomorrow ", box.text)
        keyboard.delete()
        keyboard.type(" ")
        keyboard.say("mor")
        tap("morning")
        keyboard.type("!")
        assertEquals("see you tomorrow morning!", box.text)
    }

    @Test
    fun spaceMendsASlipAndDeletePutsItBack() {
        notes()
        keyboard.say("I like teh")
        assertEquals("teh", words!![0])
        keyboard.type(" ")
        assertEquals("I like the ", box.text)
        assertEquals("Changed teh to the", keyboard.state.notice)
        keyboard.delete()
        assertEquals("I like teh ", box.text)
        keyboard.delete()
        assertEquals("I like teh", box.text)
        keyboard.type(" ")
        assertEquals("and it is not changed again", "I like teh ", box.text)
        keyboard.say("adn ")
        keyboard.say("x")
        keyboard.delete()
        keyboard.delete()
        assertEquals("after another key, Delete only deletes", "I like teh and", box.text)
    }

    @Test
    fun anAddressIsNotMended() {
        notes()
        keyboard.say("gogle.com")
        assertEquals("gogle.com", box.text)
        keyboard.say(" see you tomorow. ok")
        assertEquals("gogle.com see you tomorrow. ok", box.text)
    }

    @Test
    fun noWordsWhereTheyAreNoHelp() {
        for (type in listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_NULL,
            PROSE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
        )) {
            open(type)
            assertNull("$type", words)
            if (type != InputType.TYPE_NULL) {
                keyboard.say("teh ")
                assertEquals("teh ", box.text)
            }
        }
        app.graph.settings.suggestWords = false
        app.graph.settings.fixTypos = false
        notes()
        assertNull(words)
        keyboard.say("teh ")
        assertEquals("teh ", box.text)
    }

    private fun learnt(): List<String> = runBlocking { app.graph.words.loaded() }.map { it.word }
    private fun settle() = repeat(10) { Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle() }

    @Test
    fun learnsANewWordTheSecondTimeAndOnlyWithConsent() {
        notes()
        keyboard.say("ask Florbina ask Florbina ")
        settle()
        assertEquals("nobody agreed to this yet", emptyList<String>(), learnt())
        app.graph.settings.agreeToKeyboard()
        notes()
        keyboard.say("ask Florbina ")
        settle()
        assertEquals("once is not enough", emptyList<String>(), learnt())
        keyboard.say("and Florbina my code is q4821z q4821z ")
        settle()
        assertEquals("the word, and never the code", listOf("Florbina"), learnt())
        keyboard.say("hi flor")
        assertTrue("Florbina" in words!!)
        keyboard.hold(keyboard.state.suggestions!!.first { it.word == "Florbina" })
        press("Forget it")
        settle()
        assertEquals(emptyList<String>(), learnt())
        assertNull(card)
    }

    @Test
    fun learnsNothingInPrivateTabsAndSearches() {
        app.graph.settings.agreeToKeyboard()
        for (options in listOf(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, EditorInfo.IME_ACTION_SEARCH)) {
            notes(options)
            keyboard.say("Florbina Florbina ")
        }
        settle()
        assertEquals(emptyList<String>(), learnt())
        app.graph.settings.learnWords = false
        app.graph.settings.agreeToKeyboard()
        assertFalse("a no stays a no", app.graph.settings.learnWords)
    }

    /** Holding space or sliding along it is not typing. Whatever the press did has to go, and nothing else. */
    @Test
    fun aHeldSpaceLeavesTheTextAsItWas() {
        notes()
        // An ordinary space, the full stop that two of them make, and a word that space mends.
        for (text in listOf("hello", "hello ", "see you tomorow")) {
            box.editable.clear()
            keyboard.say(text)
            val before = box.text
            keyboard.type(" ")
            assertFalse(before == box.text)
            keyboard.takeBackSpace()
            assertEquals(before, box.text)
        }
        keyboard.type(" ")
        assertTrue("the word is still mended when they do go on", box.text.lowercase().endsWith("tomorrow "))
    }

    @Test
    fun theCursorMovesByWholeLettersAndStopsAtTheEnds() {
        open()
        keyboard.say("ab")
        keyboard.type("👍🏽")
        fun at() = Selection.getSelectionStart(box.editable)
        keyboard.moveCursor(right = true)
        assertEquals("nothing comes after the end", 6, at())
        keyboard.moveCursor(right = false)
        assertEquals("a picture is one step", 2, at())
        keyboard.moveCursor(right = true)
        assertEquals(6, at())
        repeat(9) { keyboard.moveCursor(right = false) }
        assertEquals(0, at())
        assertEquals("ab👍🏽", box.text)
    }

    /** The check reads what is in the box, so a mended or tapped word is checked like any other. */
    @Test
    fun wordsFromTheStripAreCheckedToo() {
        notes(app = CHAT)
        keyboard.say("my passwo")
        tap("password")
        keyboard.say("is hunter22")
        pause()
        assertTrue(card!!.nudge.text.isNotEmpty())
        assertEquals("my password is hunter22", box.text)
    }

    // ── Sliding ──

    /** As the keys do it: the letter where the finger lands is typed at once, and the word comes when it lifts. */
    private fun slideOver(word: String, path: GlidePath = slide(word)) {
        val landed = keyboard.state.face(word.take(1).lowercase())
        keyboard.state.typed(landed)
        keyboard.type(landed)
        keyboard.glide(landed, path)
    }

    /** What the app says after every change. */
    private fun appAnswers() = keyboard.onUpdateSelection(0, 0, box.text.length, box.text.length, -1, -1)

    @Test
    fun aSlidWordBringsItsSpaces() {
        notes()
        slideOver("hello")
        assertEquals("hello ", box.text)
        slideOver("there")
        assertEquals("hello there ", box.text)
        keyboard.type(" ")
        assertEquals("a space out of habit is not a full stop", "hello there ", box.text)
        keyboard.delete()
        keyboard.say(", see")
        slideOver("you")
        assertEquals("letters that were typed are a word of their own", "hello there, see you ", box.text)
        keyboard.type("!")
        slideOver("bring")
        assertEquals("hello there, see you! bring ", box.text)
        keyboard.say("5")
        slideOver("eggs")
        assertEquals("hello there, see you! bring 5 eggs ", box.text)
    }

    @Test
    fun quotesBracketsAndDashesGetTheRightSpaces() {
        for ((want, keys) in listOf(
            "\"hello\" there " to listOf("\"", "hello", "\"", "there"), "(maybe) see " to listOf("(", "maybe", ")", "see"),
            "Tom's dog " to listOf("tom", "'", "s", "dog"), "and/or " to listOf("and", "/", "or"), "ok - see " to listOf("ok ", "-", "see"),
            "well-known " to listOf("w", "e", "l", "l", "-", "known"), "well… maybe " to listOf("well", "…", "maybe"),
        )) {
            notes()
            for (key in keys) if (key.trim().length > 1) slideOver(key.trim()) else keyboard.say(key)
            assertEquals(want.lowercase(), box.text.lowercase())
        }
    }

    @Test
    fun aSlidWordHasTheCapitalsOfItsPlace() {
        open(PROSE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, OTHER)
        slideOver("hello")
        keyboard.type(".")
        slideOver("how")
        slideOver("are")
        assertEquals("the space before it makes it a new sentence", "Hello. How are ", box.text)
        keyboard.state.tapShift(1_000)
        slideOver("brown")
        keyboard.state.lockShift()
        slideOver("now")
        assertEquals("Hello. How are Brown NOW ", box.text)
        assertTrue(words.toString(), words!!.all { it == it.uppercase() })
    }

    @Test
    fun theStripShowsHowElseToReadIt() {
        notes()
        slideOver("good")
        assertEquals("good ", box.text)
        val others = words!!
        assertTrue(others.toString(), "god" in others && "good" !in others)
        assertTrue(keyboard.state.suggestions!!.all { it.kind == Suggestion.Kind.Other })
        appAnswers()
        assertEquals("the answer of the app changes nothing", others, words)
        tap("god")
        assertEquals("god ", box.text)
        assertTrue("then come the next words again", keyboard.state.suggestions!!.none { it.kind == Suggestion.Kind.Other })
        keyboard.type(".")
        assertEquals("god.", box.text)
    }

    @Test
    fun deleteTakesBackAWholeSlidWord() {
        notes()
        slideOver("hello")
        slideOver("there")
        keyboard.delete()
        assertEquals("hello ", box.text)
        keyboard.delete()
        assertEquals("and then letter by letter", "hello", box.text)
        slideOver("there")
        keyboard.say("x")
        keyboard.delete()
        keyboard.delete()
        assertEquals("not after another key", "hello there", box.text)
    }

    /** The space that comes with a slid word finishes the word before it, as the Space key does. */
    @Test
    fun aSlipIsMendedWhenTheNextWordIsSlid() {
        notes()
        keyboard.say("teh")
        slideOver("dog")
        assertEquals("the dog ", box.text)
        keyboard.delete()
        keyboard.delete()
        assertEquals("first the word goes, then the mend", "teh ", box.text)
        notes()
        keyboard.say("see you tomorow.")
        slideOver("bring")
        assertEquals("the letter under the finger does not make it an address", "see you tomorrow. bring ", box.text)
    }

    @Test
    fun slidingInTheMiddleNeverLeavesTwoSpaces() {
        notes()
        box.commitText("go to  shop", 1)
        box.setSelection(6, 6)
        keyboard.onUpdateSelection(11, 11, 6, 6, -1, -1)
        slideOver("their")
        assertEquals("go to their shop", box.text)
        tap(words!!.first())
        assertTrue(box.text, Regex("go to [\\w']+ shop").matches(box.text))
        slideOver("lovely")
        keyboard.delete()
        assertTrue(box.text, Regex("go to [\\w']+  shop").matches(box.text))
    }

    @Test
    fun aPathThatIsNoWordLeavesTheLetter() {
        notes()
        slideOver("g", slide("gfgfgfgf"))
        assertEquals("g", box.text)
        keyboard.glide("g", slide("hello"))
        assertEquals("hello ", box.text)
        keyboard.glide("h", slide("hello"))
        assertEquals("only right behind its own letter", "hello ", box.text)
    }

    @Test
    fun slidingWritesOnlyWhereWordsBelong() {
        fun slides(type: Int): Boolean {
            open(type)
            return keyboard.state.glides
        }
        for (type in listOf(PROSE, InputType.TYPE_CLASS_TEXT, PROSE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)) assertTrue("$type", slides(type))
        for (type in listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_NULL,
        )) assertFalse("$type", slides(type))
        app.graph.settings.suggestWords = false
        assertTrue("it does not need the strip", slides(PROSE))
        slideOver("hello")
        assertEquals("hello ", box.text)
        assertNull(words)
        app.graph.settings.glideTyping = false
        assertFalse(slides(PROSE))
        app.graph.settings.glideTyping = true
        shadowOf(app.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        assertFalse("a finger that slides over a screen reader is looking for a key", slides(PROSE))
    }

    /** The check reads what is in the box, so a slid word is checked like any other. */
    @Test
    fun slidWordsAreCheckedToo() {
        notes(app = CHAT)
        for (word in listOf("my", "password", "is")) slideOver(word)
        keyboard.say("hunter22")
        pause()
        assertTrue(card!!.nudge.text.isNotEmpty())
        assertEquals("my password is hunter22", box.text)
        notes(app = CHAT)
        for (word in listOf("want", "to", "kill", "myself")) slideOver(word)
        assertEquals("want to kill myself ", box.text)
        pause()
        assertTrue("and a cry for help arrives as it was meant", card!!.nudge.support)
    }

    private companion object {
        const val OTHER = "com.example.notes"
        const val PROSE = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        const val CHAT = "com.whatsapp"
    }

    @Test
    fun deletingTakesAWholeEmoji() {
        open()
        for (face in listOf("😀", "❤️", "👨‍👩‍👧‍👦", "🇬🇧", "é")) {
            keyboard.type("a")
            keyboard.type(face)
            keyboard.delete()
            assertEquals("a", box.text)
            keyboard.delete()
            assertEquals("", box.text)
        }
    }

    @Test
    fun aTerminalGetsKeyPresses() {
        open(InputType.TYPE_NULL)
        keyboard.delete()
        keyboard.enter()
        assertEquals(listOf(KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_ENTER), box.pressed)
    }

    @Test
    fun theNumberPadFitsTheBox() {
        open(InputType.TYPE_CLASS_PHONE)
        assertEquals("+", keyboard.state.numberExtra)
        open(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        assertEquals(".", keyboard.state.numberExtra)
        open(InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME)
        assertEquals(":", keyboard.state.numberExtra)
    }

    @Test
    fun everyEmojiIsOnePicture() {
        assertTrue(Emoji.all.size > 100)
        assertEquals(Emoji.all.size, Emoji.all.toSet().size)
        for (face in Emoji.all) assertEquals(face, face.length, Emoji.lastLength(face))
    }
}
