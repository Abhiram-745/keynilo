package app.safetykeyboard

import app.safetykeyboard.family.Trouble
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
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.data.Audience
import app.safetykeyboard.ui.screens.aloud
import app.safetykeyboard.detect.Focus
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.keyboard.SafetyKeyboardService
import app.safetykeyboard.listen.MessageListenerService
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
            openSettings()
            rule.onNodeWithText("Your privacy").scrollClear(rule).performClick()
            sees("About your privacy")
            rule.onNodeWithContentDescription("Back").performClick()
            sees("Keyboard warnings")
        }
    }

    @Test
    fun firstRun() {
        launch()
        rule.onNodeWithContentDescription("CHAT SAFELY. STAY YOU.").assertIsDisplayed()
        sees("Continue with Google")   // signing up is the first thing, for everybody
        tap("Continue with Google")
        waits("Just me")
        assertEquals("Sam", settings.name)
        tap("Just me")
        tap("Next")
        tap("Next")
        rule.onNodeWithText("Skip").assertDoesNotExist()
        tap("Got it")
        assertFalse(settings.familyWanted)
        assertFalse(settings.simpleHome)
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
        assertFalse("not before the last page", settings.onboarded)
        rule.onNodeWithContentDescription("Nearly there", substring = true).assertIsDisplayed()
        sees("Nothing is checked yet")   // no promises while both checks are off
        tap("Add someone I trust")
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Mum")   // their own name came with the account
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("07700 900123")
        rule.onNodeWithText("Save").performScrollTo().performClick()
        until { app.graph.people.items.value.size == 1 }
        rule.onNodeWithText("Add someone I trust").assertDoesNotExist()
        tap("Go to home")
        assertTrue(settings.onboarded)
        sees("Hi Sam")
        rule.onNodeWithText("Tap to finish setting up").assertIsDisplayed()
    }

    /** No connection, no room or no wish for an account: none of that may leave somebody without the checks. */
    @Test
    fun nobodyNeedsAnAccount() {
        app.account.trouble = Trouble.OFFLINE
        launch()
        tap("Continue with Google")
        waits(Trouble.OFFLINE.words)
        tap("Skip for now")
        tap("Just me")
        tap("Skip")
        rule.onNodeWithContentDescription("Turn on in 3 steps", substring = true).assertIsDisplayed()
        assertEquals(emptyList<String>(), app.server.calls)
    }

    /** Signed in, but the family server is asleep. */
    @Test
    fun aSleepingServerDoesNotHoldUpTheSetup() {
        app.server.trouble = Trouble.OFFLINE
        launch()
        tap("Continue with Google")
        waits("Just me")
    }

    @Test
    fun theSimpleHomeHasFewButtonsAndTheTabs() {
        settings.onboarded = true
        settings.simpleHome = true
        app.graph.people.save(Sample.people.first())
        launch()
        waits("Call Mum")
        rule.onNodeWithText("Recent alerts").assertDoesNotExist()
        tap("Call Mum")
        assertEquals("tel:07700 900123", shadowOf(app).nextStartedActivity.dataString)
        tap("Ask Mum to call me")
        assertEquals(Intent.ACTION_SENDTO, shadowOf(app).nextStartedActivity.action)
        tab("Help")
        sees("Call Samaritans")
        tab("People")
        sees("Your people")
        tab("Home")
        rule.onNodeWithText("Check a message").scrollClear(rule).performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        openSettings()
        rule.onNodeWithText("Message checks").assertDoesNotExist()   // the short list
        rule.onNodeWithText("Who uses this phone").scrollClear(rule).performClick()
        rule.onNodeWithText("Over 65").performClick()
        assertEquals("what older people are tricked with", setOf(Focus.MONEY), settings.closer)
        assertTrue(settings.readAloud && settings.largerText)
        rule.onNodeWithText("Strangers").scrollClear(rule).performClick()
        assertEquals("and whatever they add", Focus.entries.toSet(), settings.closer)
        rule.onNodeWithText("Under 19").performScrollTo().performClick()
        assertEquals("another person starts afresh", setOf(Focus.STRANGERS), settings.closer)
        assertFalse(settings.readAloud)
        rule.onNodeWithContentDescription("Back").performScrollTo().performClick()
        rule.onNodeWithText("All settings").scrollClear(rule).performClick()
        rule.onNodeWithText("Text and colours").scrollClear(rule).performClick()
        rule.onNodeWithText("Simple home").scrollClear(rule).performClick()
        assertFalse(settings.simpleHome)
        rule.onNodeWithContentDescription("Back").performScrollTo().performClick()
        rule.onNodeWithText("Keyboard warnings").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performScrollTo().performClick()   // the page is still where they left it
        waits("Recent alerts")   // the usual home
    }

    private fun tab(name: String) = rule.onAllNodesWithText(name).onLast().performClick()
    private fun openSettings() = rule.onNodeWithContentDescription("Settings").performClick()

    @Test
    fun whoeverClosesTheAppWhileSettingUpCarriesOnThere() {
        settings.setupBegun = true
        launch()
        rule.onNodeWithContentDescription("Turn on in 3 steps", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        sees("Continue with Google")
    }

    @Test
    fun onlyWhatIsLeftIsAsked() {
        settings.setupBegun = true
        settings.island = true
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app.getSystemService(android.os.PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
        launch()
        tap("Do this later")
        rule.onNodeWithContentDescription("Nearly there", substring = true).assertIsDisplayed()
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
        val ours = InputMethodInfo(app.packageName, SafetyKeyboardService::class.java.name, "Kaution", null)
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
        tap("Skip for now")
        tap("Set up my family")
        sees("Sign in or sign up")   // a family is the one thing that takes an account
        assertTrue(settings.familyWanted)
        assertEquals("choosing it contacts nobody", emptyList<String>(), app.account.calls + app.server.calls)
        tap("Continue with Google")
        waits("Create my family")
        rule.onNodeWithText("Do this later").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Protect this", substring = true).assertIsDisplayed()
        tap("Do this later")   // they came for the others, so this is not asked again and again
        tap("Go to home")
        rule.onNodeWithText("Finish your family").scrollClear(rule).performClick()
        tap("Connect my family")
        sees("Know when a risky message reaches your family")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Finish your family").scrollClear(rule).performClick()
        tap("Keep it just for me")
        assertFalse(settings.familyWanted)
        rule.onNodeWithText("Finish your family").assertDoesNotExist()
    }

    /** The island is no step of setting up. Home offers it, and not again to somebody who had a look and said no. */
    @Test
    fun homeOffersNothingElseUntilSomethingIsChecked() {
        settings.onboarded = true
        launch()
        sees("Tap to finish setting up")
        rule.onNodeWithText("Stop scam websites").assertDoesNotExist()
    }

    /** Messages are checked, and nothing stands in the way of a warning. */
    private fun listening() {
        settings.checkIncoming = true
        shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
            .setNotificationListenerAccessGranted(android.content.ComponentName(app, MessageListenerService::class.java), true)
        shadowOf(app.getSystemService(android.os.PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun homeSaysWhenAndroidHidesTheWarnings() {
        settings.onboarded = true
        listening()
        shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).setNotificationsEnabled(false)
        launch()
        rule.onNodeWithText("Let warnings show").scrollClear(rule).performClick()
        assertEquals(Android.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun homeOffersOneThingAtATimeAndEachOnce() {
        settings.onboarded = true
        listening()
        launch()
        rule.onNodeWithText("Warnings in any app").assertDoesNotExist()
        rule.onNodeWithText("Stop scam websites").scrollClear(rule).performClick()
        waits("Check links")
        rule.onNodeWithContentDescription("Back").performClick()
        waits("Hi ")
        rule.onNodeWithText("Stop scam websites").assertDoesNotExist()
        assertFalse("looking turns nothing on", settings.checkLinks || settings.checkPages)
        rule.onNodeWithText("Warnings in any app").scrollClear(rule).performClick()
        waits("Show the island")
        rule.onNodeWithContentDescription("Back").performClick()
        waits("Hi ")
        rule.onNodeWithText("Warnings in any app").assertDoesNotExist()
        assertFalse(settings.island)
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
        settings.onboarded = true
        launch()
        openSettings()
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
        rule.onNodeWithText("New alert").assertExists()
        read("Year 10 chat")
        rule.onNodeWithText("New alert").assertDoesNotExist()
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
        openSettings()
        rule.onNodeWithText("Message checks").scrollClear(rule).performClick()
        rule.onNodeWithText("Careful").scrollClear(rule).performClick().assertIsSelected()
        assertEquals(Carefulness.CAREFUL, settings.carefulness)
        sees("Careful flags anything")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Text and colours").scrollClear(rule).performClick()
        rule.onNodeWithText("Larger text").scrollClear(rule).performClick()
        assertTrue(settings.largerText)
    }

    @Test
    fun theWholeAppTurnsDark() {
        settings.onboarded = true
        launch().use { app ->
            openSettings()
            rule.onNodeWithText("Text and colours").scrollClear(rule).performClick()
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
        openSettings()
        rule.onNodeWithText("Message checks").scrollClear(rule).performClick()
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
        openSettings()
        rule.onNodeWithText("Message checks").scrollClear(rule).performClick()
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
    fun anAlertCanBeReadOut() {
        settings.onboarded = true
        settings.choose(Audience.OLDER)
        app.graph.alerts.add(Sample.bank.copy(time = System.currentTimeMillis()))
        ActivityScenario.launch<MainActivity>(android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ALERT, "bank"))
        waits("Read it to me")
        val words = aloud(Sample.bank, Advice.forIncoming(Sample.bank.verdict, Audience.OLDER))
        assertTrue(words, words.startsWith("Take a moment."))
        assertFalse("the message itself is not read out", Sample.BANK.take(20) in words)
    }

    @Test
    fun theDownloadNoteOpensItsPage() {
        settings.onboarded = true
        ActivityScenario.launch<MainActivity>(android.content.Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_DOWNLOAD, MainActivity.READER))
        until { rule.onAllNodesWithText("screenshot", substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty() }
    }
}
