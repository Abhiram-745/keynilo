package app.safetykeyboard

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.provider.Settings as Android
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.Appearance
import app.safetykeyboard.data.Audience
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.keyboard.SafetyKeyboardService
import app.safetykeyboard.ui.screens.ComeBack
import app.safetykeyboard.ui.theme.DarkPalette
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The whole app, tapped through like a person would. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])   // the oldest that we support, and a recent one
class AppFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val settings get() = app.graph.settings

    @Before
    fun stillPictures() {
        Android.Global.putFloat(app.contentResolver, Android.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private fun launch() = ActivityScenario.launch(MainActivity::class.java)
    private fun tap(text: String) = rule.onNodeWithText(text).performClick()
    private fun sees(text: String) = rule.onAllNodesWithText(text, substring = true).onFirst().assertIsDisplayed()
    private fun until(what: () -> Boolean) = rule.waitUntil(PATIENCE) { what() }

    @Test
    fun privacyOpensAndReturnsToSettingsWithMotionOn() {
        settings.onboarded = true
        Android.Global.putFloat(app.contentResolver, Android.Global.ANIMATOR_DURATION_SCALE, 1f)
        launch().use {
            tap("Settings")
            rule.onNodeWithText("Your privacy").scrollClear(rule).performClick()
            sees("About your privacy")
            rule.onNodeWithContentDescription("Back").performClick()
            rule.onAllNodesWithText("Settings").onLast().assertIsSelected()
        }
    }

    @Test
    fun firstRun() {
        launch()
        rule.onNodeWithContentDescription("CHAT SAFELY. STAY YOU.").assertIsDisplayed()
        tap("Get started")
        tap("Next")
        tap("Next")
        rule.onNodeWithText("Skip").assertDoesNotExist()
        tap("Got it")
        rule.onNodeWithContentDescription("Your messages never leave your phone").assertIsDisplayed()
        rule.onNodeWithText("Just me").assertIsSelected()
        tap("Carry on")
        assertFalse(settings.familyWanted)
        // Consent comes before Android's switch, and nothing is on until then.
        assertFalse(settings.checkOutgoing)
        tap("Open keyboard settings")
        sees("Before you turn this on")
        assertFalse(settings.checkOutgoing)
        tap("I agree")
        assertTrue(settings.checkOutgoing)
        assertFalse(settings.checkIncoming)
        sees("Which apps?")
        tap("Carry on")
        assertEquals(Android.ACTION_INPUT_METHOD_SETTINGS, shadowOf(app).nextStartedActivity.action)
        // What is left for later doesn't end setting up: every other switch gets its turn, too.
        tap("Do this later")
        rule.onNodeWithContentDescription("Keep it running", substring = true).assertIsDisplayed()
        tap("Allow it")
        assertEquals(Android.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, shadowOf(app).nextStartedActivity.action)
        tap("Do this later")
        rule.onNodeWithContentDescription("See it at a glance", substring = true).assertIsDisplayed()
        assertFalse(settings.island)
        tap("Turn on the island")
        assertTrue(settings.island)
        assertEquals(Android.ACTION_MANAGE_OVERLAY_PERMISSION, shadowOf(app).nextStartedActivity.action)
        tap("Do this later")
        assertFalse("not before the last page", settings.onboarded)
        rule.onNodeWithContentDescription("You’re all set", substring = true).assertIsDisplayed()
        tap("Add someone I trust")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("Mum")
        rule.onAllNodes(hasSetTextAction())[2].performTextInput("07700 900123")
        rule.onNodeWithText("Save").performScrollTo().performClick()
        until { app.graph.people.items.value.size == 1 }
        sees("Then you can ask Mum")
        tap("Go to home")
        assertTrue(settings.onboarded)
        sees("Hi there")
        rule.onNodeWithText("Tap to finish setting up").assertIsDisplayed()
    }

    @Test
    fun whoeverClosesTheAppWhileSettingUpCarriesOnThere() {
        settings.setupBegun = true
        launch()
        rule.onNodeWithContentDescription("Turn on in 3 steps", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        tap("Get started")
    }

    @Test
    fun onlyWhatIsLeftIsAsked() {
        settings.setupBegun = true
        settings.island = true
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app.getSystemService(android.os.PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
        launch()
        tap("Do this later")
        rule.onNodeWithContentDescription("You’re all set", substring = true).assertIsDisplayed()
    }

    /** Finding the way back from Android's settings is the hardest part of setting up, so the app does it. */
    @Test
    fun theAppComesBackWhenTheKeyboardIsSwitchedOn() {
        settings.onboarded = true
        settings.checkOutgoing = true
        val scenario = launch()
        lateinit var activity: MainActivity
        scenario.onActivity { activity = it }
        ComeBack.once(activity, step = 0)
        scenario.moveToState(Lifecycle.State.STARTED)
        fun pause() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        pause()
        assertNull("nothing is on yet, so they stay where they are", shadowOf(app).nextStartedActivity)
        val ours = InputMethodInfo(app.packageName, SafetyKeyboardService::class.java.name, "Keynilo", null)
        val keyboards = shadowOf(app.getSystemService(InputMethodManager::class.java))
        keyboards.setInputMethodInfoList(listOf(ours))
        keyboards.setEnabledInputMethodInfoList(listOf(ours))
        pause()
        val back = shadowOf(app).nextStartedActivity
        assertEquals(MainActivity::class.java.name, back.component?.className)
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP, back.flags)
        pause()
        assertNull("only once", shadowOf(app).nextStartedActivity)
    }

    @Test
    fun familyModeWaitsOnHomeUntilItIsFinishedOrDropped() {
        launch()
        tap("Get started")
        tap("Skip")
        tap("Family mode")
        tap("Carry on")
        repeat(3) { tap("Do this later") }
        // The family is a step of setting up as well, and can wait like all the others.
        sees("A guardian gets a short note")
        assertTrue(settings.familyWanted)
        assertEquals("choosing it contacts nobody", emptyList<String>(), app.account.calls + app.server.calls)
        tap("Do this later")
        tap("Go to home")
        rule.onNodeWithText("Finish family mode").scrollClear(rule).performClick()
        tap("Connect my family")
        sees("A guardian gets a short note")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Finish family mode").scrollClear(rule).performClick()
        tap("Keep it just for me")
        assertFalse(settings.familyWanted)
        rule.onNodeWithText("Nobody is told anything until you connect").assertDoesNotExist()
    }

    @Test
    fun aMessageCanBeCheckedFromHelp() {
        settings.onboarded = true
        launch()
        rule.onNodeWithText("Help").performClick()
        rule.onNodeWithText("Check a message").scrollClear(rule).performClick()
        rule.onNodeWithText("Paste a message").assertIsDisplayed()
    }

    @Test
    fun homeOffersThePersonTheyChose() {
        settings.onboarded = true
        app.graph.people.save(Sample.people.first())
        launch()
        until { rule.onAllNodesWithText("Something feels off?").fetchSemanticsNodes().isNotEmpty() }
        tap("Ask ${Sample.people.first().name.substringBefore(' ')}")
        assertEquals("a text to them, for the person to send", Intent.ACTION_SENDTO, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun decliningLeavesEverythingOff() {
        launch()
        tap("I already set it up")
        rule.onNodeWithText("Settings").performClick()
        tap("Check notifications")
        sees("Before you turn this on")
        tap("Not now")
        assertFalse(settings.checkIncoming)
        assertTrue(settings.watchedApps.isEmpty())
    }

    @Test
    fun anAlertCanBeMarkedAsFineAndUndone() {
        settings.onboarded = true
        app.graph.alerts.add(Sample.bank.copy(time = System.currentTimeMillis() - 600_000))
        launch()
        until { app.graph.alerts.items.value.isNotEmpty() }
        rule.onNodeWithText("+44 7700 900482").scrollClear(rule).performClick()
        rule.onNodeWithContentDescription("Take a moment").assertIsDisplayed()
        tap("It’s fine")
        until { app.graph.alerts.items.value.single().state == AlertState.FINE }
        tap("Undo")
        until { app.graph.alerts.items.value.single().state == AlertState.OPEN }
    }

    @Test
    fun theHeadsUpOpensItsAlert() {
        settings.onboarded = true
        app.graph.alerts.add(Sample.chat.copy(time = System.currentTimeMillis()))
        ActivityScenario.launch<MainActivity>(android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, "chat"))
        until { rule.onAllNodesWithText("nobody likes you just leave").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("You did nothing wrong").assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        sees("Hi there")
    }

    @Test
    fun theDotGoesOnceTheNewestAlertHasBeenRead() {
        settings.onboarded = true
        app.graph.alerts.add(Sample.bank.copy(time = System.currentTimeMillis() - 600_000))
        app.graph.alerts.add(Sample.chat.copy(time = System.currentTimeMillis() - 60_000))
        launch()
        until { app.graph.alerts.items.value.size == 2 }
        fun read(sender: String) {
            rule.onNodeWithText(sender).scrollClear(rule).performClick()
            rule.onNodeWithContentDescription("Back").performClick()
        }
        read("+44 7700 900482")
        rule.onNodeWithContentDescription("Alerts, something new").assertExists()
        read("Year 10 chat")
        rule.onNodeWithContentDescription("Alerts, something new").assertDoesNotExist()
    }

    @Test
    fun theListOfRecentAppsOpensHomeAndNotAnOldAlert() {
        settings.onboarded = true
        app.graph.alerts.add(Sample.chat.copy(time = System.currentTimeMillis()))
        val old = android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, "chat").addFlags(android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        ActivityScenario.launch<MainActivity>(old)
        sees("Hi there")
    }

    @Test
    fun aMissingAlertDoesNotLeaveAnEmptyScreen() {
        settings.onboarded = true
        ActivityScenario.launch<MainActivity>(android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, "../nope"))
        until { rule.onAllNodesWithText("That alert is gone").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aPersonCanBeAddedAndAsked() {
        settings.onboarded = true
        launch()
        rule.onAllNodesWithText("People").onLast().performClick()
        tap("Add a person")
        tap("Save")
        sees("Add a name")
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Mum")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("07700 900123")
        rule.onNodeWithText("Save").performScrollTo().performClick()
        until { app.graph.people.items.value.size == 1 }
        rule.onNodeWithText("Family · 07700 900123").performClick()
        tap("Ask for a call back")
        val text = shadowOf(app).nextStartedActivity
        assertEquals("smsto", text.data?.scheme)
        assertTrue("Could you call me" in text.getStringExtra("sms_body")!!)
    }

    @Test
    fun samaritansIsOneTapAway() {
        settings.onboarded = true
        launch()
        rule.onNodeWithText("Help").performClick()
        tap("Call Samaritans")
        val call = shadowOf(app).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_DIAL, call.action)   // it opens the dialler: nothing is called by accident
        assertEquals("tel:116123", call.data.toString())
    }

    @Test
    fun choicesAreKept() {
        settings.onboarded = true
        launch()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Careful").scrollClear(rule).performClick().assertIsSelected()
        assertEquals(Carefulness.CAREFUL, settings.carefulness)
        sees("Careful flags anything")
        rule.onNodeWithText("Look and language").scrollClear(rule).performClick()
        rule.onNodeWithText("Larger text").scrollClear(rule).performClick()
        assertTrue(settings.largerText)
    }

    @Test
    fun theWholeAppTurnsDark() {
        settings.onboarded = true
        launch().use { app ->
            rule.onNodeWithText("Settings").performClick()
            rule.onNodeWithText("Look and language").scrollClear(rule).performClick()
            rule.onNodeWithText("System").assertIsSelected()
            rule.onNodeWithText("Dark").performClick().assertIsSelected()
            assertEquals(Appearance.DARK, settings.appearance)
            app.onActivity {
                assertFalse("the clock is light, on a dark page", WindowCompat.getInsetsController(it.window, it.window.decorView).isAppearanceLightStatusBars)
                assertEquals(DarkPalette.page.toArgb(), (it.window.decorView.background as ColorDrawable).color)
            }
            rule.onNodeWithText("Light").performClick()
            rule.waitForIdle()
            app.onActivity { assertTrue(WindowCompat.getInsetsController(it.window, it.window.decorView).isAppearanceLightStatusBars) }
        }
    }

    @Test
    fun historyIsDeletedOnlyAfterAsking() {
        settings.onboarded = true
        app.graph.alerts.add(Sample.bank.copy(time = System.currentTimeMillis()))
        launch()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Delete alert history").scrollClear(rule).performClick()
        assertEquals(1, runBlocking { app.graph.alerts.loaded() }.size)
        tap("Delete it")
        until { app.graph.alerts.items.value.isEmpty() }
    }

    @Test
    fun sharedTextIsCheckedAndNotSaved() {
        settings.onboarded = true
        val share = android.content.Intent(app, MainActivity::class.java).setAction(android.content.Intent.ACTION_SEND).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, Sample.BANK)
        ActivityScenario.launch<MainActivity>(share)
        until { rule.onAllNodes(hasText("Asks for your bank code")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(app.graph.alerts.items.value.isEmpty())
    }

    @Test
    fun theExampleWarningWorks() {
        settings.onboarded = true
        launch()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Checking").scrollClear(rule).performClick()
        rule.onNodeWithText("See an example warning").scrollClear(rule).performClick()
        until { rule.onAllNodesWithText("Hold on a sec").fetchSemanticsNodes().isNotEmpty() }
        tap("Clear reply")
        until { rule.onAllNodesWithText("Hold on a sec").fetchSemanticsNodes().isEmpty() }
        tap("Put it back")
        sees("OK the code is 48")
    }

    private fun waits(text: String) = until { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    /** A second heads-up while the first is still on the screen. */
    @Test
    fun aNewHeadsUpReplacesTheAlertThatIsOpen() {
        settings.onboarded = true
        val now = System.currentTimeMillis()
        app.graph.alerts.add(Sample.chat.copy(time = now - 60_000))
        app.graph.alerts.add(Sample.bank.copy(time = now))
        fun note(id: String) = android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, id)
        val scenario = ActivityScenario.launch<MainActivity>(note("chat"))
        waits("nobody likes you just leave")
        tap("Block sender")
        waits("I’ve blocked them")
        scenario.onActivity { androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, note("bank")) }
        waits(Sample.BANK)
        until { rule.onAllNodesWithText("I’ve blocked them").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithContentDescription("Back").performClick()
        waits("Hi there")   // and not the first one again
    }

    @Test
    fun askingFromTheHeadsUpStaysWithItsAlert() {
        settings.onboarded = true
        app.graph.alerts.add(Sample.bank.copy(time = System.currentTimeMillis()))
        ActivityScenario.launch<MainActivity>(android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, "bank").putExtra(MainActivity.EXTRA_ASK, true))
        waits("Add a person")   // there is nobody to ask yet
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Mum")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("07700 900123")
        rule.onNodeWithText("Save").performScrollTo().performClick()
        until { shadowOf(app).peekNextStartedActivity()?.data?.scheme == "smsto" }
        waits(Sample.BANK)
    }

    @Test
    fun anOlderPersonCanCallFirst() {
        settings.onboarded = true
        settings.audience = Audience.OLDER
        app.graph.people.save(Sample.people.first())
        app.graph.alerts.add(Sample.bank.copy(time = System.currentTimeMillis()))
        ActivityScenario.launch<MainActivity>(android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, "bank"))
        waits("Call Mum")
        tap("Call Mum")
        assertEquals("tel:07700 900123", shadowOf(app).nextStartedActivity.dataString)
    }

    @Test
    fun theDownloadNoteOpensItsPage() {
        settings.onboarded = true
        ActivityScenario.launch<MainActivity>(android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_DOWNLOAD, MainActivity.READER))
        until { rule.onAllNodesWithText("screenshot", substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty() }
    }
}
