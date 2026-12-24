package app.safetykeyboard

import android.content.Intent
import android.provider.Settings as Android
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.family.Invitation
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.family.User
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Families, tapped through like a person would. The account and the server are stand-ins: see FamilySupport.kt. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])   // the oldest that we support, and a recent one
class FamilyFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val account get() = app.account
    private val server get() = app.server

    @Before
    fun start() {
        Android.Global.putFloat(app.contentResolver, Android.Global.ANIMATOR_DURATION_SCALE, 0f)
        app.graph.settings.onboarded = true
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun there(text: String) = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun sees(text: String) = rule.waitUntil(PATIENCE) { there(text) }
    private fun type(field: Int, text: String) = rule.onAllNodes(hasSetTextAction())[field].performScrollTo().performTextInput(text)
    private fun launch() = ActivityScenario.launch(MainActivity::class.java)

    /** From the People tab, as somebody would find it. */
    private fun openFamily(): ActivityScenario<MainActivity> = launch().also {
        rule.onAllNodesWithText("People").onLast().performClick()
        rule.onNodeWithText("Family alerts").scrollClear(rule).performClick()
        sees("A guardian gets a short note")
    }

    private fun signInByEmail() {
        type(0, "priya@example.com")
        tap("Email me a code")
        sees("We sent a six-digit code to priya@example.com.")
        type(0, "424242")
        tap("Carry on")
    }

    private fun inFamily(me: Member) {
        account.known = true
        account.user.value = User("user_1", "${me.name.lowercase()}@example.com")
        server.family = Shahs.seenBy(me)
    }

    @Test
    fun readingAboutItStartsNothing() {
        openFamily()
        rule.onNodeWithText("Messages stay private").performScrollTo().assertIsDisplayed()
        assertEquals(emptyList<String>(), account.calls + server.calls)
    }

    @Test
    fun aFamilyIsMadeAndSomebodyInvited() {
        openFamily()
        tap("Create a family")
        sees("So that your family knows it’s you")
        signInByEmail()
        sees("You’ll be its first guardian")
        type(0, "The Shahs")
        type(1, "Priya")
        tap("Create it")
        sees("You’re a guardian here.")
        assertTrue(server.calls.toString(), "create The Shahs as Priya" in server.calls)
        sees("All quiet")
        tap("Invite somebody")
        rule.onNodeWithText("Make a code").performClick()
        sees("K7M4-XQ2P")
        assertTrue("invite member" in server.calls)
        rule.onNodeWithText("Send the code").performClick()
        rule.runOnIdle {
            @Suppress("DEPRECATION") val letter = shadowOf(app).nextStartedActivity.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)!!
            assertTrue(letter, "K7M4-XQ2P" in letter && "The Shahs" in letter)
        }
    }

    /** People leave the app to read the email. Android may close it meanwhile. */
    @Test
    fun theCodePageComesBack() {
        val scenario = openFamily()
        tap("Create a family")
        type(0, "priya@example.com")
        tap("Email me a code")
        sees("We sent a six-digit code")
        scenario.recreate()
        sees("We sent a six-digit code to priya@example.com.")
        type(0, "111111")
        tap("Carry on")
        sees(Trouble.CODE.words)
        rule.onNode(hasSetTextAction()).performTextReplacement("424242")
        tap("Carry on")
        sees("You’ll be its first guardian")
    }

    @Test
    fun joiningAsksBeforeAnythingIsShared() {
        server.invited = Invitation("The Shahs", Role.MEMBER, listOf("Priya", "Dev"))
        openFamily()
        tap("I have a code")
        tap("Continue with Google")
        sees("You’ll see whose family it is before you join")
        type(0, "k7m4-xq2p")
        type(1, "Sam")
        tap("Carry on")
        sees("Priya and Dev would like to know when a high-risk message reaches this phone.")
        assertFalse("nobody has joined yet", server.calls.any { it.startsWith("join") })
        tap("Join without alerts")
        sees("Priya and Dev are your guardians.")
        assertTrue(server.calls.toString(), "join K7M4-XQ2P as Sam" in server.calls)
        assertFalse(server.calls.any { it.startsWith("share") })
        rule.onNodeWithText("Share alerts").assertIsOff()

        rule.onNodeWithText("Share alerts").performClick()   // asks again, with everything that a guardian gets and does not get
        sees("What they never get")
        assertFalse(server.calls.any { it.startsWith("share") })
        rule.waitUntil(PATIENCE) { !there("Priya and Dev are your guardians.") }   // the page before has a switch of the same name
        tap("Share alerts")
        sees("Guardians hear about high-risk messages")
        rule.onNodeWithText("Share alerts").assertIsOn()
        assertTrue("share true" in server.calls)

        rule.onNodeWithText("Share alerts").performClick()   // off again takes one tap
        sees("Nobody is told anything")
        assertEquals("share false", server.calls.last { it.startsWith("share") })
    }

    /** The page asks the server how things are whenever it opens, and that can take a while. */
    @Test
    fun aNoIsHeardWhileThePageIsStillAsking() {
        inFamily(Shahs.sam)
        runBlocking { app.graph.families.refresh() }
        val answer = CompletableDeferred<Unit>()
        server.slow = answer
        launchInFamily("Guardians hear about high-risk messages")
        rule.waitUntil(PATIENCE) { server.slow == null }   // it has asked
        rule.onNodeWithText("Share alerts").performClick()
        sees("Nobody is told anything")
        assertTrue(server.calls.toString(), "share false" in server.calls)
        answer.complete(Unit)   // now it hears how things were before, which must not count any more
        rule.waitForIdle()
        rule.onNodeWithText("Share alerts").assertIsOff()
    }

    @Test
    fun aWrongCodeIsSaidOnThePage() {
        account.arrive()
        openFamily()
        tap("I have a code")
        type(0, "AAAA2222")
        type(1, "Sam")
        tap("Carry on")
        sees(Trouble.INVITE.words)
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitUntil(PATIENCE) { !there(Trouble.INVITE.words) }
    }

    @Test
    fun aFamilyIsWaitingForWhoSignsInAgain() {
        server.family = Shahs.seenBy(Shahs.sam)
        openFamily()
        tap("I’m in a family already")
        tap("Continue with Google")
        sees("Priya and Dev are your guardians.")
        rule.onNodeWithText("Share alerts").assertIsOn()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("The Shahs").scrollClear(rule).assertIsDisplayed()   // on the People page now
    }

    @Test
    fun leavingAsksNobody() {
        inFamily(Shahs.sam)
        launchInFamily("Priya and Dev are your guardians.")
        tap("Leave this family")
        sees("nobody has to agree")
        rule.onNodeWithText("Leave").performClick()
        sees("A guardian gets a short note")
        assertEquals("leave", server.calls.last { it != "family" })
        assertTrue("the account is still there", account.user.value != null)
    }

    @Test
    fun theAccountCanBeDeletedInTheApp() {
        inFamily(Shahs.sam)
        launchInFamily("Priya and Dev are your guardians.")
        tap("Delete my account")
        sees("You can’t undo it")
        rule.onNodeWithText("Delete it").performClick()
        sees("This is the only part that needs an account")
        assertEquals("delete", account.calls.last())
        assertTrue("leave" in server.calls)
    }

    @Test
    fun aGuardianSeesWhatCameInAndLooksAfterTheList() {
        inFamily(Shahs.priya)
        server.past = Shahs.alerts
        launchInFamily("You’re a guardian here.")
        sees("Possible scam message detected")
        sees("No alert doesn’t mean that all is well")
        rule.onNodeWithText("Grandad Joe").performScrollTo().performClick()
        sees("Remove Grandad Joe?")
        rule.onNodeWithText("Remove them").performClick()
        rule.waitUntil(PATIENCE) { "remove Grandad Joe" in server.calls }
    }

    @Test
    fun aMemberTriesOutWhetherAlertsArrive() {
        inFamily(Shahs.sam)
        launchInFamily("Priya and Dev are your guardians.")
        tap("Send a test alert")
        rule.waitUntil(PATIENCE) { server.calls.any { it.startsWith("raise test ") } }
    }

    @Test
    fun aCodeCanBeTakenBack() {
        inFamily(Shahs.priya)
        server.open = listOf(Shahs.invite)
        launchInFamily("You’re a guardian here.")
        sees("K7M4-XQ2P")
        tap("K7M4-XQ2P")
        sees("Nobody can join with this code any more")
        rule.onNodeWithText("Cancel the code").performClick()
        rule.waitUntil(PATIENCE) { "cancel K7M4XQ2P" in server.calls && !there("K7M4-XQ2P") }
    }

    @Test
    fun withoutAConnectionThePageSaysSoAndKeepsWhatItKnows() {
        inFamily(Shahs.sam)
        runBlocking { app.graph.families.refresh() }
        server.trouble = Trouble.OFFLINE
        launchInFamily(Trouble.OFFLINE.words)
        sees("Priya and Dev are your guardians.")
    }

    /** This is where the notification of a guardian leads. */
    private fun launchInFamily(words: String) {
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_FAMILY, true))
        sees(words)
    }
}
