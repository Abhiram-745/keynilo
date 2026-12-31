package app.safetykeyboard

import android.content.Intent
import android.provider.Settings as Android
import app.safetykeyboard.data.Person
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.RiskKind
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.SharedSettings
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.family.User
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
        sees("Know when a risky message reaches your family")
    }

    private fun signInByEmail() {
        type(0, "priya@example.com")
        tap("Email me a code")
        sees("We sent a six-digit code to priya@example.com.")
        type(0, "424242")   // the sixth digit sends it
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
        tap("Set up my family")
        sees("No password needed")
        signInByEmail()
        sees("One tap makes it")
        type(0, "Priya")
        sees("Priya’s family")   // a name to start with
        tap("Change")
        rule.onAllNodes(hasSetTextAction())[1].performTextReplacement("The Shahs")
        tap("Create my family")
        sees("K7M4-XQ2P")   // the invitation is there without another tap
        assertTrue(server.calls.toString(), "create The Shahs as Priya" in server.calls)
        assertTrue("invite member" in server.calls)
        rule.onNodeWithText("Send the invitation").performScrollTo().performClick()
        rule.runOnIdle {
            @Suppress("DEPRECATION") val letter = shadowOf(app).nextStartedActivity.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)!!
            assertTrue(letter, "K7M4-XQ2P" in letter && "The Shahs" in letter && "/join#K7M4XQ2P" in letter)
        }
    }

    /** People leave the app to read the email. Android may close it meanwhile. */
    @Test
    fun theCodePageComesBack() {
        val scenario = openFamily()
        tap("Set up my family")
        type(0, "priya@example.com")
        tap("Email me a code")
        sees("We sent a six-digit code")
        scenario.recreate()
        sees("We sent a six-digit code to priya@example.com.")
        type(0, "111111")
        sees(Trouble.CODE.words)
        rule.onNode(hasSetTextAction()).performTextReplacement("424242")
        sees("One tap makes it")
    }

    @Test
    fun joiningAsksBeforeAnythingIsShared() {
        server.invited = Invitation("The Shahs", Role.MEMBER, listOf("Priya", "Dev"))
        openFamily()
        tap("I have an invitation")
        tap("Continue with Google")
        sees("Or type in the code")
        type(0, "k7m4-xq2p")   // the name came with Google, and the last letter sends it
        sees("Priya and Dev would like to know when a high-risk message reaches this phone.")
        assertFalse("nobody has joined yet", server.calls.any { it.startsWith("join") })
        tap("Join without alerts")
        sees("Priya and Dev are your guardians.")
        assertTrue(server.calls.toString(), "join K7M4-XQ2P as Sam" in server.calls)
        assertFalse(server.calls.any { it.startsWith("share") })
        rule.onNodeWithText("Share alerts").assertIsOff()

        rule.onNodeWithText("Share alerts").performClick()   // asks again, with everything that a guardian gets and does not get
        sees("What they never see")
        assertFalse(server.calls.any { it.startsWith("share") })
        rule.waitUntil(PATIENCE) { !there("Priya and Dev are your guardians.") }   // the page before has a switch of the same name
        tap("Share alerts")
        sees("Guardians hear about risky messages")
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
        launchInFamily("Guardians hear about risky messages")
        rule.waitUntil(PATIENCE) { server.slow == null }   // it has asked
        rule.onNodeWithText("Share alerts").performClick()
        sees("Nobody is told anything")
        assertTrue(server.calls.toString(), "share false" in server.calls)
        answer.complete(Unit)   // now it hears how things were before, which must not count any more
        rule.waitForIdle()
        rule.onNodeWithText("Share alerts").assertIsOff()
    }

    @Test
    fun anOpenedInvitationLeadsStraightToTheFamily() {
        server.invited = Invitation("The Shahs", Role.MEMBER, listOf("Priya"))
        open("${BuildConfig.INVITE_URL}#K7M4XQ2P")
        tap("Continue with Google")
        sees("Join The Shahs?")   // the name is known, so nothing has to be typed
        assertFalse("opening it joins nothing", server.calls.any { it.startsWith("join") })
        tap("Join and share alerts")
        sees("Priya is your guardian.")
        assertTrue(server.calls.toString(), "join K7M4XQ2P as Sam, sharing" in server.calls)
    }

    @Test
    fun anInvitationWaitsUntilTheAppIsSetUp() {
        app.graph.settings.onboarded = false
        open("kaution://join/K7M4XQ2P")
        sees("Your invitation is waiting")
        assertTrue(app.graph.settings.familyWanted)
        assertEquals(emptyList<String>(), account.calls + server.calls)
        server.invited = Invitation("The Shahs", Role.MEMBER, listOf("Priya"))
        rule.onNodeWithText("Continue with Google").performClick()
        sees("Join The Shahs?")   // nobody asks who it is for: the invitation says so
        tap("Join and share alerts")
        rule.waitUntil(PATIENCE) { rule.onAllNodesWithContentDescription("Turn on in 3 steps", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("whoever is looked out for gets the simple app", app.graph.settings.simpleHome)
        repeat(2) { rule.onNodeWithText("Do this later").performClick() }
        rule.onNodeWithText("Add Priya’s number").performClick()
        type(1, "07700 900123")   // the name is there already
        tap("Save")
        rule.waitUntil(PATIENCE) { app.graph.people.items.value.size == 1 }
        rule.onNodeWithText("Go to home").performClick()
        sees("Call Priya")
    }

    /** From the first page to an invitation in four taps, and nothing to type. */
    @Test
    fun aFamilyIsMadeInFourTaps() {
        app.graph.settings.onboarded = false
        launch()
        rule.onNodeWithText("Continue with Google").performClick()
        sees("Set up my family")
        rule.onNodeWithText("Set up my family").performClick()
        sees("It’s called “Sam’s family”.")
        tap("Create my family")
        sees("K7M4-XQ2P")
        assertTrue(server.calls.toString(), "create Sam’s family as Sam" in server.calls)
        tap("Carry on")
        rule.waitUntil(PATIENCE) { rule.onAllNodesWithContentDescription("Protect this", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Do this later").performClick()
        rule.onNodeWithText("Go to home").performClick()
        sees("Invite your family")
        assertFalse(app.graph.settings.familyWanted)
        assertFalse(app.graph.settings.simpleHome)
    }

    @Test
    fun whoeverComesBackWithAFamilyIsNotAskedAgain() {
        app.graph.settings.onboarded = false
        server.family = Shahs.seenBy(Shahs.priya)
        launch()
        rule.onNodeWithText("Continue with Google").performClick()
        sees("Welcome back to The Shahs")
        rule.waitUntil(PATIENCE) { rule.onAllNodesWithContentDescription("Protect this", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Opening the page twice must not use up two of the ten codes, but a code that went out belongs to somebody. */
    @Test
    fun onlyASentCodeIsUsedUp() {
        inFamily(Shahs.priya)
        launchInFamily("You’re a guardian here.")
        fun invite() {
            tap("Invite somebody")
            sees("Send the invitation")
        }
        invite()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitUntil(PATIENCE) { !there("Send the invitation") }
        invite()
        assertEquals(1, server.calls.count { it == "invite member" })
        tap("Send the invitation")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitUntil(PATIENCE) { !there("Send the invitation") }
        invite()
        rule.waitUntil(PATIENCE) { server.calls.count { it == "invite member" } == 2 }
    }

    /** A name on Home is a person to reach. It once led to the question whether to remove them. */
    @Test
    fun aNameOnHomeOpensThatPerson() {
        inFamily(Shahs.priya)
        runBlocking {
            app.graph.families.refresh()
            app.graph.people.save(Person("Sam", "Family", "07700 900123")).join()
        }
        launch()
        sees("Hi ")
        rule.onNodeWithText("Sam").scrollClear(rule).performClick()
        sees("Shares alerts")
        assertFalse(there("Remove Sam?"))
        tap("Call Sam")
        assertEquals("tel:07700 900123", shadowOf(app).nextStartedActivity.dataString)
        rule.onNodeWithContentDescription("Back").performClick()
        sees("Hi ")
    }

    @Test
    fun theAccountIsInSettings() {
        launch()
        rule.onNodeWithContentDescription("Settings").performClick()
        tap("Account")
        tap("Continue with Google")
        sees("Your account stays")
        tap("Sign out")
        rule.onAllNodesWithText("Sign out").onLast().performClick()
        rule.waitUntil(PATIENCE) { "sign out" in account.calls && there("Sign in with Google or your email") }
    }

    @Test
    fun anInvitationDoesNotMoveSomebodyWhoHasAFamily() {
        inFamily(Shahs.sam)
        open("${BuildConfig.INVITE_URL}#AAAA2222")
        sees("You’re in The Shahs already")
        assertFalse(server.calls.any { it.startsWith("look") || it.startsWith("join") })
    }

    @Test
    fun onlyRealInvitationsCount() {
        for (link in listOf("https://example.com/join#K7M4XQ2P", "${BuildConfig.INVITE_URL}#K7M4", "${BuildConfig.INVITE_URL}#K7M4XQ2P&x", "kaution://join/", "keynilo://join/", "")) assertEquals(link, null, Invite.codeIn(link))
        assertEquals("K7M4XQ2P", Invite.codeIn(Shahs.invite.link))
        assertEquals("K7M4XQ2P", Invite.codeIn("kaution://join/K7M4XQ2P"))
        assertEquals("K7M4XQ2P", Invite.codeIn("keynilo://join/K7M4XQ2P"))
    }

    @Test
    fun theInviterSeesWhoJoined() {
        inFamily(Shahs.priya)
        launchInFamily("You’re a guardian here.")
        tap("Invite somebody")
        rule.onNodeWithText("Another guardian").performClick()
        rule.waitUntil(PATIENCE) { "invite guardian" in server.calls && there("K7M4-XQ2P") }
        server.open = emptyList()
        server.family = server.family!!.let { it.copy(members = it.members + Member("9", "Aunt Mia", Role.GUARDIAN)) }
        rule.waitUntil(PATIENCE) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))
            there("Aunt Mia joined!")
        }
        assertFalse(there("Send the invitation"))
    }

    private fun open(link: String) = ActivityScenario.launch<MainActivity>(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link)).setPackage(app.packageName))

    @Test
    fun aWrongCodeIsSaidOnThePage() {
        account.arrive()
        openFamily()
        tap("I have an invitation")
        type(1, "Sam")
        type(0, "AAAA2222")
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
        sees("Know when a risky message reaches your family")
        assertEquals("leave", server.calls.last { it != "see" })
        assertTrue("the account is still there", account.user.value != null)
    }

    @Test
    fun theAccountCanBeDeletedInTheApp() {
        inFamily(Shahs.sam)
        launchInFamily("Priya and Dev are your guardians.")
        tap("Account")
        sees("It can’t be undone")
        tap("Delete my account")
        sees("You can’t undo it")
        rule.onNodeWithText("Delete it").performClick()
        sees("I’m in a family already")
        assertEquals("delete", account.calls.last())
        assertTrue("leave" in server.calls)
    }

    @Test
    fun aGuardianSeesWhatCameInAndLooksAfterTheList() {
        inFamily(Shahs.priya)
        server.past = Shahs.alerts
        launchInFamily("You’re a guardian here.")
        sees("Sam may have got a scam message")
        sees("No alert doesn’t mean that all is well")
        rule.onNodeWithText("Grandad Joe").performScrollTo().performClick()
        sees("Add Grandad Joe’s number")   // the person comes first, and taking them out last
        rule.onNodeWithText("Remove from the family").performScrollTo().performClick()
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

    /** Being signed in runs out by itself. The page has to offer the way back. */
    @Test
    fun whoeverWasSignedOutCanSignInAgain() {
        inFamily(Shahs.priya)
        runBlocking { app.graph.families.refresh() }
        server.signedOut = true
        account.known = false
        account.user.value = null
        launchInFamily("Alerts still work")
        sees("You’re a guardian here.")
        server.signedOut = false
        tap("Sign in again")
        tap("Continue with Google")
        rule.waitUntil(PATIENCE) { there("Invite somebody") && !there("Alerts still work") }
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

    /** The page works without the AI, and nobody but a guardian has it. */
    @Test
    fun aGuardianSeesHowTheMonthWent() {
        inFamily(Shahs.priya)
        server.past = Shahs.month.map { it.copy(at = it.at - Sample.NOW + System.currentTimeMillis()) }
        launchInFamily("You’re a guardian here.")
        tap("Family insights")
        sees("More alerts than last week")
        assertFalse("the page starts short", there("There were 6 alerts this week"))
        assertTrue("no AI is claimed", there("Counted on this phone"))
        tap("In a few words")
        assertTrue(there("There were 6 alerts this week, up from 2 the week before. 5 of the 6 were about Grandad Joe."))
        rule.onNodeWithText("Agree on a family rule").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Person by person").performScrollTo().assertIsDisplayed()
    }

    /** Nothing can be changed until they say yes, and then only what they said yes to. */
    @Test
    fun aGuardianChangesSettingsAfterAYes() {
        inFamily(Shahs.priya)
        launchInFamily("You’re a guardian here.")
        tap("Grandad Joe")
        rule.onNodeWithText("Ask Grandad Joe first").performScrollTo().assertIsDisplayed()
        assertFalse(there("How careful?"))
        server.family = Shahs.seenBy(Shahs.priya, Shahs.priya, Shahs.joe.copy(settings = SharedSettings(simpleHome = true), revision = 1))
        // Not with runBlocking: the open page may be asking too, and it needs this thread to finish.
        CoroutineScope(Dispatchers.IO).launch { app.graph.families.refresh() }
        rule.waitUntil(5_000) { there("How careful?") }
        tap("Larger text")
        rule.waitUntil(5_000) { there("How careful?") && server.family?.members?.last()?.settings == SharedSettings(largerText = true, simpleHome = true) }
        assertEquals("Priya", server.family?.members?.last()?.changedBy)
    }

    @Test
    fun aMemberDecidesWhoChangesSettings() {
        inFamily(Shahs.sam)
        launchInFamily("Guardians hear about risky messages")
        tap("Let guardians help with settings")
        assertEquals("a question comes first", null, server.family?.mine?.settings)
        rule.onNodeWithText("Let them help").performScrollTo().performClick()
        rule.waitUntil(5_000) { server.family?.mine?.settings != null }
        rule.waitUntil(5_000) { there("You’re told about every change") }
        tap("Let guardians help with settings")
        rule.waitUntil(5_000) { server.family?.mine?.settings == null }
    }

    @Test
    fun aMemberHasNoInsights() {
        inFamily(Shahs.sam)
        launchInFamily("Guardians hear about risky messages")
        assertFalse(there("Family insights"))
    }

    private fun tapNotification(line: String, kind: RiskKind = RiskKind.SCAM) = ActivityScenario.launch<MainActivity>(
        Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_FAMILY, true).putExtra(MainActivity.EXTRA_KIND, kind.id).putExtra(MainActivity.EXTRA_LINE, line),
    )

    @Test
    fun aFamilyAlertOpensWithWhatToDo() {
        inFamily(Shahs.priya)
        runBlocking {
            app.graph.families.refresh()
            app.graph.people.save(Person("Sam", "Family", "07700 900123")).join()
        }
        server.past = listOf(FamilyAlert(RiskKind.SCAM, "Sam", System.currentTimeMillis() - 60_000, clock = "14:32", member = "3"))
        tapNotification("Sam · 14:32")
        sees("What to do now")
        sees("Sam may have got a scam message")
        tap("Call Sam")
        assertEquals("tel:07700 900123", shadowOf(app).nextStartedActivity.dataString)
        tap("See all family alerts")
        sees("You’re a guardian here.")
        tap("Sam may have got a scam message")   // the row leads to the same page
        sees("What to do now")
    }

    @Test
    fun withoutANumberItCanBeAdded() {
        inFamily(Shahs.priya)
        runBlocking { app.graph.families.refresh() }
        server.past = listOf(FamilyAlert(RiskKind.DISTRESS, "Grandad Joe", System.currentTimeMillis(), clock = "09:05"))
        tapNotification("Grandad Joe · 09:05", RiskKind.DISTRESS)
        sees("Who can help")
        tap("Add Grandad Joe’s number")
        sees("Add a person")
        type(1, "07700 900456")   // the name is there already
        tap("Save")
        sees("Call Grandad Joe")
    }

    /** Any app can start our page. It must not get us to say something about somebody. */
    @Test
    fun anAlertThatNobodySentIsNotShown() {
        inFamily(Shahs.priya)
        runBlocking { app.graph.families.refresh() }
        tapNotification("Sam · 03:33")
        sees("You’re a guardian here.")
        assertFalse(there("What to do now"))
    }
}
