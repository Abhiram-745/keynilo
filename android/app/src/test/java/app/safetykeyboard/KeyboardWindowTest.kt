package app.safetykeyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.lifecycle.Lifecycle
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.keyboard.Alternates
import app.safetykeyboard.keyboard.Card
import app.safetykeyboard.keyboard.CardAction
import app.safetykeyboard.keyboard.Glide
import app.safetykeyboard.keyboard.GlidePath
import app.safetykeyboard.keyboard.KeyboardState
import app.safetykeyboard.keyboard.KeyboardSurface
import app.safetykeyboard.keyboard.Suggestion
import app.safetykeyboard.keyboard.Keys
import app.safetykeyboard.keyboard.SafetyKeyboardService
import app.safetykeyboard.keyboard.Shift
import app.safetykeyboard.keyboard.Spoken
import app.safetykeyboard.data.Appearance
import app.safetykeyboard.keyboard.WordList
import app.safetykeyboard.ui.theme.SafetyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The view that the service hands to Android, drawn for real. KeyboardServiceTest covers what the keys do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29, 35])
class KeyboardWindowTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val typed = StringBuilder()
    private var picker = 0
    private var moved = 0
    private val picked = mutableListOf<String>()
    private val state = KeyboardState()

    private fun show() = rule.setContent {
        SafetyTheme {
            Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
                KeyboardSurface(
                    state,
                    object : Keys {
                        override fun type(text: String) { typed.append(text) }
                        override fun delete() { if (typed.isNotEmpty()) typed.deleteAt(typed.lastIndex) }
                        override fun deleteWord() = typed.setLength(typed.trimEnd().lastIndexOf(' ') + 1)
                        override fun enter() = Unit
                        override fun shield() = Unit
                        override fun switchKeyboard() { picker++ }
                        override fun moveCursor(right: Boolean) { moved += if (right) 1 else -1 }
                        override fun pick(suggestion: Suggestion) { picked += suggestion.word }
                        override fun hold(suggestion: Suggestion) { picked += "held ${suggestion.word}" }
                        override fun glide(landed: String, path: GlidePath) { typed.append("<$landed ${reader.read(path, "").firstOrNull()}>") }
                    },
                )
            }
        }
    }

    private val reader by lazy { Glide(WordList.get(rule.activity)) }
    private fun key(face: String) = rule.onNodeWithContentDescription(Spoken.of(face))

    /** Slides a finger over these letters without lifting it, as fast as people do. */
    private fun slideOver(letters: String, finger: Int = 0) {
        val spots = letters.map { key("$it").fetchSemanticsNode().boundsInRoot.center }
        rule.onRoot().performTouchInput {
            down(finger, spots[0])
            for ((from, to) in spots.zipWithNext()) for (i in 1..8) moveTo(finger, from + (to - from) * (i / 8f))
        }
    }

    private fun lift(finger: Int = 0) = rule.onRoot().performTouchInput { up(finger) }
    private fun later(ms: Long) { rule.mainClock.advanceTimeBy(ms) }

    @Test
    fun holdingALetterGivesItsNumberOrSign() {
        show()
        key("e").performTouchInput { down(center) }
        assertEquals("the letter is there at once", "e", typed.toString())
        later(500)
        rule.onNodeWithText("é").assertDoesNotExist()   // a picture, so silent for screen readers
        key("e").performTouchInput { up() }
        assertEquals("3", typed.toString())
        key("a").performTouchInput { longClick(durationMillis = 700) }
        key("p").performTouchInput { longClick(durationMillis = 700) }
        assertEquals("also at the edges of the screen", "3@0", typed.toString())
    }

    @Test
    fun slidingAlongSpaceMovesTheCursorAndTypesNothing() {
        show()
        fun slide(to: Int, ms: Long = 0) {
            key("Space").performTouchInput { down(center) }
            later(ms)
            key("Space").performTouchInput {
                repeat(10) { moveBy(Offset((to / 10f).dp.toPx(), 0f)) }
                up()
            }
        }
        slide(to = 60)
        assertEquals("", typed.toString())
        assertTrue("$moved steps to the right", moved in 3..5)
        moved = 0
        slide(to = -60)
        assertTrue("$moved steps to the left", moved in -5..-3)
        moved = 0
        slide(to = 8)
        assertEquals("a finger that shakes a little still types a space", " " to 0, typed.toString() to moved)
        later(1_000)
        assertEquals("the list of keyboards stays closed", 0, picker)
    }

    @Test
    fun emojisAreOneTapAwayAndTheirGroupsToo() {
        show()
        rule.onNodeWithContentDescription("Emoji").performClick()
        rule.onNodeWithContentDescription("Food").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("🍕").performClick()
        assertEquals("🍕", typed.toString())
    }

    @Test
    fun slidingChoosesAnAccentAndMovingAwayKeepsTheLetter() {
        show()
        key("e").performTouchInput { down(center) }
        later(500)
        key("e").performTouchInput { moveBy(Offset(40.dp.toPx(), 0f)); up() }
        assertEquals("é", typed.toString())
        key("e").performTouchInput { down(center) }
        later(500)
        key("e").performTouchInput { moveBy(Offset(0f, 150.dp.toPx())); up() }
        assertEquals("ée", typed.toString())
        state.lockShift()
        rule.waitForIdle()
        key("U").performTouchInput { down(center) }
        later(500)
        key("U").performTouchInput { moveBy(Offset((-40).dp.toPx(), 0f)); up() }
        assertEquals("a capital has capital accents", "éeÚ", typed.toString())
    }

    @Test
    fun slidingOverTheLettersWritesAWord() {
        state.glides = true
        show()
        slideOver("helo")
        assertEquals("the first letter is there at once", "h", typed.toString())
        lift()
        assertEquals("h<h hello>", typed.toString())
        typed.clear()
        slideOver("as")
        lift()
        assertEquals("also to the next key", "a<a as>", typed.toString())
        typed.clear()
        state.tapShift(1_000)
        rule.waitForIdle()
        key("P").performTouchInput { down(center) }
        val spots = "peace".map { key("$it").fetchSemanticsNode().boundsInRoot.center }
        rule.onRoot().performTouchInput {
            for ((from, to) in spots.zipWithNext()) for (i in 1..8) moveTo(from + (to - from) * (i / 8f))
            up()
        }
        assertEquals("the word needs to know that it began with a capital", "P<P peace>", typed.toString())
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xxhdpi")
    fun slidingWorksWithThePhoneOnItsSide() {
        state.glides = true
        show()
        slideOver("thanks")
        lift()
        assertEquals("t<t thanks>", typed.toString())
    }

    @Test
    fun aSlipOfTheFingerIsStillATap() {
        state.glides = true
        show()
        val wide = key("g").fetchSemanticsNode().boundsInRoot.width
        for ((from, by) in listOf(0f to .4f, -.45f to .9f, .4f to .5f)) {   // from there, in keys from the middle, and how far it slips
            typed.clear()
            key("g").performTouchInput { down(center + Offset(from * wide, 0f)); moveBy(Offset(by * wide, 0f)); up() }
            assertEquals("$from and $by", "g", typed.toString())
        }
    }

    @Test
    fun slidingWritesNothingWhereItIsOff() {
        show()
        slideOver("helo")
        lift()
        assertEquals("h", typed.toString())
        state.glides = true
        key("Numbers and symbols").performClick()
        rule.waitForIdle()
        typed.clear()
        slideOver("1234")
        lift()
        assertEquals("only over letters", "1", typed.toString())
    }

    /** Fast thumbs: the next key goes down before the finger that writes has lifted. */
    @Test
    fun theWordComesBeforeWhatTheOtherThumbTypes() {
        state.glides = true
        show()
        slideOver("helo")
        key("Space").performTouchInput { down(1, center); up(1) }
        assertEquals("h<h hello> ", typed.toString())
        slideOver("p", finger = 1)
        lift(1)
        lift()
        assertEquals("and the first finger has nothing more to say", "h<h hello> p", typed.toString())
        typed.clear()
        key("t").performTouchInput { down(0, center) }
        key("o").performTouchInput { down(1, center); up(1) }
        key("t").performTouchInput { moveBy(0, Offset(400f, 0f)); up(0) }
        assertEquals("a letter that is not the last one any more is not taken back", "to", typed.toString())
    }

    /** A busy phone hears of the moves when it has time again, all at once. By then the key looks as if it had been held. */
    @Test
    @OptIn(ExperimentalTestApi::class)
    fun aSlideThatThePhoneHearsOfTooLateIsStillASlide() {
        state.glides = true
        show()
        /** A finger that begins to slide after [wait] ms, on a phone that sees nothing for a while. */
        fun slideOn(letters: String, wait: Long) {
            val busy = 600L
            val spots = letters.map { key("$it").fetchSemanticsNode().boundsInRoot.center }
            val moves = spots.zipWithNext().flatMap { (from, to) -> (1..8).map { from + (to - from) * (it / 8f) } }
            rule.onRoot().performTouchInput {
                down(spots[0])
                updatePointerTo(0, spots.last())
                moveWithHistory(moves.indices.map { wait - busy + 4 * it }, moves, busy)
                up()
            }
        }
        slideOn("helo", wait = 40L)
        assertEquals("h<h hello>", typed.toString())
        typed.clear()
        slideOn("er", wait = 400L)
        assertTrue("held for a while, and only then slid to the choice next to it: $typed", typed.toString() in listOf("é", "3", "è"))
    }

    @Test
    fun aGlideThatAndroidTakesAwayWritesNothing() {
        state.glides = true
        show()
        slideOver("helo")
        rule.onRoot().performTouchInput { cancel() }
        assertEquals("h", typed.toString())
        slideOver("is")
        lift()
        assertEquals("hi<i is>", typed.toString())
    }

    /** From the signs of a number box straight to a chat: the keys stay where they are and only change their faces. */
    @Test
    fun theLettersAreFoundAfterEveryChangeOfKeys() {
        state.glides = true
        state.start(numbers = true, enter = "next")
        show()
        state.toggleSymbols()
        rule.waitForIdle()
        state.start(numbers = false, enter = "send")
        rule.waitForIdle()
        slideOver("helo")
        lift()
        assertEquals("h<h hello>", typed.toString())
    }

    @Test
    fun holdingAKeyIsTheSameWhenSlidingWrites() {
        state.glides = true
        slidingChoosesAnAccentAndMovingAwayKeepsTheLetter()
    }

    @Test
    fun holdingTheFullStopGivesTheOtherPunctuation() {
        show()
        for ((steps, sign) in listOf(0 to ",", -1 to "?", 1 to "!", -2 to "…", 2 to ":", -3 to ";", -4 to "-")) {
            typed.clear()
            key(".").performTouchInput { down(center) }
            assertEquals(".", typed.toString())
            later(500)
            key(".").performTouchInput { moveBy(Offset(steps * 40.dp.toPx(), 0f)); up() }
            assertEquals(sign, typed.toString())
        }
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xxhdpi")
    fun theFullStopIsThereWithThePhoneOnItsSide() {
        show()
        key(",").assertDoesNotExist()
        key(".").performTouchInput { longClick(durationMillis = 700) }
        assertEquals(",", typed.toString())
    }

    @Test
    fun everyAccentCanBeReachedOnTheSmallestPhone() {
        for (face in ('a'..'z').map { "$it" } + ('A'..'Z').map { "$it" } + listOf(".", "'", "\"", "£")) {
            val options = Alternates.of(face)
            assertTrue("$face has something to offer", options.isNotEmpty())
            assertEquals("$face says something twice", options.distinct(), options)
            assertTrue("$face has too many", options.size <= 8)
            assertTrue("$face offers itself", face !in options)
        }
        assertTrue("é" in Alternates.of("e") && "É" in Alternates.of("E") && "ŵ" in Alternates.of("w"))
        assertTrue("ß has no capital on a keyboard", "ß" in Alternates.of("S"))
    }

    @Test
    fun everyKeyHasANameThatCanBeSaid() {
        assertEquals("Full stop", Spoken.of("."))
        assertEquals("Capital A", Spoken.of("A"))
        assertEquals("e acute", Spoken.of("é"))
        assertEquals("Capital e acute", Spoken.of("É"))
        assertEquals("Space", Spoken.of("Space"))
        val faces = ('a'..'z').map { "$it" } + ('A'..'Z').map { "$it" } + ('0'..'9').map { "$it" } + KeyboardState.EVERY_SIGN
        for (face in faces + faces.flatMap(Alternates::of)) {
            val said = Spoken.of(face)
            assertTrue("\"$face\" is said as \"$said\"", said.length > 1 || said[0] in 'a'..'z' || said[0] in '0'..'9')
        }
    }

    /** What TalkBack is really told, through the same door that Android uses. */
    @Test
    fun screenReadersKnowWhichButtonsAreKeys() {
        state.card = Card(Explain.alreadySent, listOf(CardAction("Close") {}))
        show()
        rule.waitForIdle()
        fun View.compose(): View? = if (accessibilityNodeProvider != null) this else (this as? ViewGroup)?.children?.firstNotNullOfOrNull { it.compose() }
        val tree = rule.activity.window.decorView.compose()!!.accessibilityNodeProvider
        fun info(node: SemanticsNodeInteraction) = tree.createAccessibilityNodeInfo(node.fetchSemanticsNode().id)!!
        for (name in listOf("q", "Space", "Delete", "Shift", "Numbers and symbols")) assertTrue(name, info(key(name)).isTextEntryKey)
        for (name in listOf("Return", "Keynilo")) assertFalse("$name must not fire when a finger lifts", info(key(name)).isTextEntryKey)
        assertFalse(info(rule.onNodeWithText("Close")).isTextEntryKey)
    }

    @Test
    fun aScreenReaderKeepsItsPlaceAndHearsWhichPageThisIs() {
        show()
        fun page() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).fetchSemanticsNode().config[SemanticsProperties.PaneTitle]
        assertEquals("Letters", page())
        val before = key("Numbers and symbols").fetchSemanticsNode().id
        key("Numbers and symbols").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("Symbols", page())
        assertEquals("the focus stays on the key that was pressed", before, key("Letters").fetchSemanticsNode().id)
        key("Emoji").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("Emoji", page())
        key("Letters").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()

        val more = key("e").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals("e acute", more[1].label)
        rule.runOnUiThread { more[1].action() }
        assertEquals("é", typed.toString())
    }

    /** A thumb that rests on one key while the other hand types on must not take anything back. */
    @Test
    fun aRestingFingerChangesNothing() {
        show()
        key("e").performTouchInput { down(0, center) }
        key("r").performTouchInput { down(1, center); up(1) }
        later(800)
        key("e").performTouchInput { up(0) }
        assertEquals("er", typed.toString())
    }

    @Test
    fun shiftCanBeTappedHeldAndUsedAsOnAComputer() {
        show()
        key("Shift").performTouchInput { longClick(durationMillis = 700) }
        assertEquals(Shift.Locked, state.shift)
        key("Shift").performClick()
        assertEquals(Shift.Off, state.shift)
        key("Shift").performTouchInput { down(0, center) }
        later(600)
        key("A").performTouchInput { down(1, center); up(1) }
        key("B").performTouchInput { down(1, center); up(1) }
        key("Shift").performTouchInput { up(0) }
        assertEquals("AB", typed.toString())
        assertEquals("letting go ends it", Shift.Off, state.shift)
        key("Shift").performSemanticsAction(SemanticsActions.OnLongClick)
        assertEquals("with TalkBack", Shift.Locked, state.shift)
    }

    @Test
    fun holdingDeleteGoesOnAndGetsFaster() {
        typed.append("one two three four five six seven eight nine ten")
        show()
        key("Delete").performTouchInput { down(center) }
        val all = typed.length
        assertEquals("one letter at first", "one two three four five six seven eight nine te", typed.toString())
        later(400)
        assertEquals("and a pause", all, typed.length)
        later(300)
        assertTrue("then letter by letter: $typed", all - typed.length in 3..8)
        later(1_800)
        key("Delete").performTouchInput { up() }
        val left = typed.toString()
        assertTrue("then word by word: $left", left.length < 20)
        later(1_000)
        assertEquals("and it stops", left, typed.toString())
    }

    /** The window keeps its size, or a tap that is on its way would land somewhere else when a warning opens. */
    @Test
    fun aWarningDoesNotMoveTheKeysAndTheAppAboveStaysTouchable() {
        val service = Robolectric.buildService(SafetyKeyboardService::class.java).create().get()
        rule.runOnUiThread { rule.activity.setContentView(service.onCreateInputView()) }
        rule.waitForIdle()
        fun insets() = InputMethodService.Insets().also { rule.runOnUiThread { service.onComputeInsets(it) } }
        val screen = rule.activity.window.decorView.height
        val before = insets()
        val space = key("Space").getBoundsInRoot()
        assertTrue("$before of $screen", before.contentTopInsets in screen / 3..screen * 4 / 5)
        assertEquals(InputMethodService.Insets.TOUCHABLE_INSETS_REGION, before.touchableInsets)
        assertFalse("the chat above", before.touchableRegion.contains(10, before.contentTopInsets - 5))
        assertTrue("the keys", before.touchableRegion.contains(10, screen - 5))

        rule.runOnUiThread { service.state.card = Card(Explain.alreadySent, emptyList()) }
        rule.waitForIdle()
        val after = insets()
        assertTrue("the chat makes room for the card", after.contentTopInsets < before.contentTopInsets)
        assertTrue(after.touchableRegion.contains(10, after.contentTopInsets + 5))
        assertEquals(space, key("Space").getBoundsInRoot())
    }

    @Test
    fun theWordStripCanBeTappedHeldAndHeard() {
        state.suggestions = listOf(Suggestion("teh", Suggestion.Kind.Typed), Suggestion("the", Suggestion.Kind.Fix), Suggestion("Florbina", Suggestion.Kind.Own))
        show()
        val before = key("q").getBoundsInRoot()
        rule.onNodeWithContentDescription("Keep teh").performClick()
        rule.onNodeWithContentDescription("Change to the").performClick()
        rule.onNodeWithContentDescription("Suggestion, Florbina").performClick().performTouchInput { longClick() }
        assertEquals(listOf("teh", "the", "Florbina", "held Florbina"), picked)
        for (name in listOf("Keep teh", "Change to the", "Suggestion, Florbina")) rule.onNodeWithContentDescription(name).assertTouchHeightIsEqualTo(48.dp)
        state.notice = "Changed teh to the"
        rule.onNodeWithContentDescription("Changed teh to the").assertExists()
        state.suggestions = emptyList()
        rule.waitForIdle()
        assertEquals("an empty strip keeps its place", before, key("q").getBoundsInRoot())
        state.card = Card(Explain.alreadySent, emptyList())
        rule.waitForIdle()
        assertEquals("and so does the strip that makes way for a card", before.top, key("q").getBoundsInRoot().top)
    }

    @Test
    fun bottomPunctuationStaysWhenACardReplacesTheExtraRow() {
        show()
        key(",").performClick()
        key("?").performClick()
        assertEquals(",?", typed.toString())
        val before = key("q").getBoundsInRoot()
        state.card = Card(Explain.alreadySent, emptyList())
        rule.waitForIdle()
        key(",").assertExists()
        key("?").assertDoesNotExist()
        assertEquals("the letters stay under the fingers", before.top, key("q").getBoundsInRoot().top)
    }

    /** The bar at the bottom for gestures, the taller one with three buttons, and a camera at the side in landscape. */
    @Test
    @Config(sdk = [35])   // Robolectric has no such insets before Android 11
    fun theKeysKeepClearOfTheBarsAndTheCamera() {
        show()
        val view = rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        fun inset(left: Int, bottom: Int, buttons: Int = 0) = rule.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bottom))
                .setInsets(WindowInsetsCompat.Type.captionBar(), Insets.of(0, 0, 0, buttons))
                .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(left, 0, 0, 0)).build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        val density = rule.density.density
        val plain = key("Space").getBoundsInRoot()
        for (bar in listOf(24, 48)) {
            inset(0, (bar * density).toInt())
            rule.waitForIdle()
            assertEquals("bar of $bar", (plain.bottom - bar.dp).value, key("Space").getBoundsInRoot().bottom.value, 1f)
        }
        inset(0, (24 * density).toInt(), buttons = (48 * density).toInt())
        rule.waitForIdle()
        assertEquals("Android 15 with its own buttons", (plain.bottom - 48.dp).value, key("Space").getBoundsInRoot().bottom.value, 1f)
        inset((40 * density).toInt(), 0)
        rule.waitForIdle()
        assertTrue(key("q").getBoundsInRoot().left >= 40.dp)
    }

    /** Two-thumb typing: the next key goes down before the last one comes up. */
    @Test
    fun keysActInTheOrderInWhichTheyArePressed() {
        show()
        val space = rule.onNodeWithContentDescription("Space")
        rule.onNodeWithContentDescription("o").performTouchInput { down(center) }
        space.performTouchInput { down(1, center) }
        rule.onNodeWithContentDescription("o").performTouchInput { up() }
        rule.onNodeWithContentDescription("w").performTouchInput { down(2, center) }
        space.performTouchInput { up(1) }
        rule.onNodeWithContentDescription("w").performTouchInput { up(2) }
        assertEquals("o w", typed.toString())
        space.performTouchInput { longClick(durationMillis = 700) }
        assertEquals("holding it opens the list, and types nothing", "o w", typed.toString())
        assertEquals(1, picker)
    }

    /** Also while it is open, because the settings page has a text box of its own. */
    @Test
    fun theKeyboardIsAsLightOrDarkAsThePersonChose() {
        val settings = rule.activity.graph.settings
        val service = Robolectric.buildService(SafetyKeyboardService::class.java).create().get()
        rule.runOnUiThread { rule.activity.setContentView(service.onCreateInputView()) }
        /** Android's own buttons under the keys are dark on a light keyboard. */
        fun light(): Boolean {
            rule.waitForIdle()
            return service.window.window!!.let { WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightNavigationBars }
        }
        assertTrue("a phone by day", light())
        settings.appearance = Appearance.DARK
        assertFalse(light())
        settings.appearance = Appearance.SYSTEM
        assertTrue(light())
    }

    /** Android 12 hides the window after it has destroyed the service. */
    @Test
    fun lateCallsAfterTheEndAreHarmless() {
        val service = Robolectric.buildService(SafetyKeyboardService::class.java).create().destroy().get()
        service.onWindowHidden()
        service.onWindowShown()
        assertEquals(Lifecycle.State.DESTROYED, service.lifecycle.currentState)
    }

    @Test
    fun theServiceDrawsTheKeyboard() {
        val service = Robolectric.buildService(SafetyKeyboardService::class.java).create().get()
        rule.runOnUiThread { rule.activity.setContentView(service.onCreateInputView()) }
        for (key in listOf("q", "Shift", "Delete", "Space", "Keynilo", "Return")) rule.onNodeWithContentDescription(key).assertExists()
        rule.onNodeWithContentDescription("Keynilo").performClick()
        rule.onNodeWithText("Switch keyboard").assertExists()
        assertEquals("the card is the service's own", "Keynilo", service.state.card?.nudge?.title)
    }
}
