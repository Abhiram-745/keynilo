package app.safetykeyboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle
import android.provider.Settings as Android
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.connect.CheckActivity
import app.safetykeyboard.connect.CheckCopiedActivity
import app.safetykeyboard.connect.CheckTile
import app.safetykeyboard.connect.Given
import app.safetykeyboard.data.Person
import app.safetykeyboard.detect.Direction
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The ways in from the rest of Android: selected text, Share, the clipboard, the tile and the shortcuts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])
class ConnectTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val board get() = app.getSystemService(ClipboardManager::class.java)

    @Before
    fun stillPictures() {
        Android.Global.putFloat(app.contentResolver, Android.Global.ANIMATOR_DURATION_SCALE, 0f)
        app.graph.settings.onboarded = true
    }

    private fun selected(text: String, readOnly: Boolean) = Intent(app, CheckActivity::class.java).setAction(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
        .putExtra(Intent.EXTRA_PROCESS_TEXT, text).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, readOnly)
    private fun shared(text: String) = Intent(app, CheckActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    private fun waitFor(text: String) = rule.waitUntil(PATIENCE) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun selectedTextIsAnsweredOverTheOtherApp() {
        ActivityScenario.launch<CheckActivity>(selected(Sample.BANK, readOnly = true)).use {
            waitFor("Asks for your bank code")
            rule.onNodeWithText("I got it").assertIsSelected()
            assertTrue("nothing is saved", runBlocking { app.graph.alerts.loaded() }.isEmpty())
            it.onActivity { sheet -> assertEquals("nothing goes back to the other app", android.app.Activity.RESULT_CANCELED, shadowOf(sheet).resultCode) }
            tap("Done")
            rule.waitUntil(PATIENCE) { closed(it) }
        }
    }

    private fun closed(scenario: ActivityScenario<CheckActivity>): Boolean {
        rule.waitForIdle()
        var gone = false
        try { scenario.onActivity { gone = it.isFinishing } } catch (_: RuntimeException) { gone = true }   // destroyed already
        return gone
    }

    @Test
    fun textThatCanStillBeChangedIsADraft() {
        assertEquals(Given.Words("hello", Direction.OUTGOING), Given.from(selected("hello", readOnly = false)))
        assertEquals(Given.Words("hello", Direction.INCOMING), Given.from(selected("hello", readOnly = true)))
    }

    @Test
    fun whatOtherAppsSendIsNotTrusted() {
        assertEquals(Given.Nothing(), Given.from(Intent(Intent.ACTION_SEND).setType("text/plain")))
        assertEquals(Given.Nothing(), Given.from(shared("  \n ")))
        assertEquals(Given.Nothing(), Given.from(Intent()))
        assertEquals(2_000, (Given.from(shared("a".repeat(9_000))) as Given.Words).text.length)
        fun picture(address: String) = Given.from(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, Uri.parse(address)))
        assertEquals(Given.Nothing(), picture("file:///data/data/app.safetykeyboard/files/vault"))
        assertEquals(Given.Picture(Uri.parse("content://media/1")), picture("content://media/1"))
    }

    @Test
    fun copiedTextIsChecked() {
        board.setPrimaryClip(ClipData.newPlainText("", Sample.BANK))
        ActivityScenario.launch(CheckCopiedActivity::class.java).use { waitFor("Asks for your bank code") }
    }

    @Test
    fun anEmptyClipboardSaysWhatToDo() {
        ActivityScenario.launch(CheckCopiedActivity::class.java).use {
            waitFor("Nothing copied yet")
            tap("Paste or type it instead")
            val next = shadowOf(app).nextStartedActivity
            assertEquals(MainActivity::class.java.name, next.component?.className)
            assertTrue(next.getBooleanExtra(MainActivity.EXTRA_CHECK, false))
        }
    }

    @Test
    fun aCopiedPasswordIsLeftAlone() {
        val clip = ClipData.newPlainText("", "correct horse battery")
        clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        board.setPrimaryClip(clip)
        assertEquals(Given.Nothing(secret = true), Given.copied(app))
        board.setPrimaryClip(ClipData(ClipDescription("", arrayOf("image/png")), ClipData.Item(Uri.parse("content://media/1"))))
        assertEquals(Given.Picture(Uri.parse("content://media/1")), Given.copied(app))
    }

    @Test
    fun theOnlyTrustedPersonIsOneTapAway() {
        runBlocking { app.graph.people.save(Person("Mum", "Family", "07700 900123")).join() }
        ActivityScenario.launch<CheckActivity>(shared(Sample.BANK)).use {
            waitFor("Asks for your bank code")
            tap("Ask someone I trust")
            val text = shadowOf(app).nextStartedActivity
            assertEquals("smsto:07700 900123", text.data.toString())
            assertFalse("the message stays here", "bank" in text.getStringExtra("sms_body")!!)
        }
    }

    @Test
    fun aLongerLookOpensTheAppWithTheSameMessage() {
        ActivityScenario.launch<CheckActivity>(shared(Sample.BANK)).use {
            waitFor("Asks for your bank code")
            tap("Open in Safety Keyboard")
            val next = shadowOf(app).nextStartedActivity
            assertEquals(MainActivity::class.java.name, next.component?.className)
            assertEquals(Sample.BANK, next.getStringExtra(Intent.EXTRA_TEXT))
        }
    }

    @Test
    @Config(sdk = [29])   // from Android 14 on this goes through System UI, which is not here
    fun theTileOpensTheCheckForCopiedText() {
        val tile = Robolectric.buildService(CheckTile::class.java).create().get()
        tile.onClick()
        assertEquals(CheckCopiedActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
    }

    /** A shortcut that points nowhere only shows itself on a phone. */
    @Test
    fun everyShortcutLeadsSomewhere() {
        val shortcuts = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/shortcuts.xml")).getElementsByTagName("intent")
        assertEquals(4, shortcuts.length)
        for (i in 0 until shortcuts.length) {
            val target = shortcuts.item(i).attributes
            assertEquals(app.packageName, target.getNamedItem("android:targetPackage").nodeValue)
            app.packageManager.getActivityInfo(android.content.ComponentName(app, target.getNamedItem("android:targetClass").nodeValue), 0)
        }
    }

    @Test
    fun shortcutsOpenTheirPage() {
        fun open(change: Intent.() -> Unit) = ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java).apply(change))
        open { putExtra(MainActivity.EXTRA_CHECK, true) }.use { waitFor("Check a message") }
        open { putExtra(MainActivity.EXTRA_ASK, true) }.use { waitFor("Add a person") }
        open { putExtra(MainActivity.EXTRA_TAB, "Help") }.use { waitFor("Call Samaritans") }
        open { addCategory(android.app.Notification.INTENT_CATEGORY_NOTIFICATION_PREFERENCES) }.use { waitFor("Keyboard warnings") }
    }
}
