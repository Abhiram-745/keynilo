package app.safetykeyboard

import android.app.Notification
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle
import android.provider.Settings as Android
import android.util.SizeF
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.island.Note
import app.safetykeyboard.island.PhoneIsland
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Notice
import app.safetykeyboard.family.FamilyNotes
import app.safetykeyboard.connect.Doors
import app.safetykeyboard.connect.CheckActivity
import app.safetykeyboard.connect.CheckCopiedActivity
import app.safetykeyboard.connect.CheckTile
import app.safetykeyboard.connect.Given
import app.safetykeyboard.connect.ButtonsWidget
import app.safetykeyboard.connect.HomeWidget
import app.safetykeyboard.connect.SafetyWidget
import app.safetykeyboard.connect.Tip
import app.safetykeyboard.connect.TipWidget
import app.safetykeyboard.connect.WeekWidget
import app.safetykeyboard.connect.NoteReceiver
import app.safetykeyboard.data.Alert
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.Person
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.Policy
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.listen.Warnings
import app.safetykeyboard.ui.screens.Protection
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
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
            tap("Open in Keynilo")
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

    @Test
    fun theWidgetSaysWhatIsOnAndNothingElse() {
        val manager = shadowOf(AppWidgetManager.getInstance(app))
        val id = manager.createWidget(HomeWidget::class.java, R.layout.widget_protection)
        app.graph.alerts.add(Sample.bank.copy(time = System.currentTimeMillis()))
        app.graph.stats.addChecked()
        SafetyWidget.refresh(app)
        val card = manager.getViewFor(id)
        assertEquals("Nearly there", card.findViewById<View>(R.id.widget_title).contentDescription)
        fun words(state: Protection, checked: Int) = HomeWidget.views(app, SizeF(340f, 150f), state, checked).apply(app, FrameLayout(app)).findViewById<TextView>(R.id.widget_help).text
        assertEquals("286 checked this week", words(Protection.On, 286))
        assertEquals("1 message checked this week", words(Protection.Partly, 1))
        assertEquals("Tap to switch it on", words(Protection.Off, 9))
        card.findViewById<View>(R.id.widget_check).performClick()
        assertEquals(CheckCopiedActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
    }

    @Test
    fun theQuickButtonsLeadToTheirPages() {
        val card = ButtonsWidget.views(app, SizeF(340f, 150f)).apply(app, FrameLayout(app))
        fun press(id: Int) = card.findViewById<View>(id).performClick().let { shadowOf(app).nextStartedActivity }
        assertEquals(CheckCopiedActivity::class.java.name, press(R.id.widget_check).component?.className)
        assertTrue(press(R.id.widget_ask).getBooleanExtra(MainActivity.EXTRA_ASK, false))
        assertEquals("Help", press(R.id.widget_get_help).getStringExtra(MainActivity.EXTRA_TAB))
    }

    @Test
    fun theArrowOnATipBringsTheNextOne() {
        val day = LocalDate.of(2026, 12, 25)
        val first = Tip.today(app, day)
        TipWidget().onReceive(app, Intent(app, TipWidget::class.java).setAction(TipWidget.NEXT))
        assertEquals(Tip.entries[(first.ordinal + 1) % Tip.entries.size], Tip.today(app, day))
        assertEquals(Tip.entries[(first.ordinal + 2) % Tip.entries.size], Tip.today(app, day.plusDays(1)))
    }

    /** Android refuses an update whose pictures take more than one and a half screens, and an odd size must not break the drawing. */
    @Test
    fun everyWidgetCanBeDrawnAtAnySize() {
        val quiet = Sample.week.map { it.copy(checked = 0) }
        for (size in listOf(SizeF(40f, 40f), SizeF(110f, 110f), SizeF(180f, 400f), SizeF(410f, 200f), SizeF(800f, 90f))) {
            val all = Protection.entries.map { HomeWidget.views(app, size, it, 286) } + WeekWidget.views(app, size, Sample.week) + WeekWidget.views(app, size, quiet) +
                ButtonsWidget.views(app, size) + Tip.entries.map { TipWidget.views(app, size, it) }
            all.forEach { it.apply(app, FrameLayout(app)) }
        }
    }

    private fun note(alert: Alert): Notification {
        if (android.os.Build.VERSION.SDK_INT >= 33) shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        Warnings.show(app, alert)
        return app.getSystemService(NotificationManager::class.java).activeNotifications.single().notification
    }

    @Test
    fun aHeadsUpCanBeSettledWithoutOpeningTheApp() {
        val alert = Sample.bank.copy(time = System.currentTimeMillis())
        runBlocking { app.graph.alerts.add(alert).join() }
        val note = note(alert)
        assertEquals(listOf("Ask someone", "It’s fine"), note.actions.map { it.title })
        val fine = shadowOf(note.actions[1].actionIntent)
        assertTrue(fine.isBroadcast)
        NoteReceiver().onReceive(app, fine.savedIntent)   // the pretend Android does not deliver to receivers without a filter
        rule.waitUntil(PATIENCE) { app.graph.alerts.items.value.single().state == AlertState.FINE }
        assertTrue(app.getSystemService(NotificationManager::class.java).activeNotifications.isEmpty())
        note.actions[0].actionIntent.send()
        val asked = shadowOf(app).nextStartedActivity
        assertTrue(asked.getBooleanExtra(MainActivity.EXTRA_ASK, false))
        assertEquals("about this very alert", alert.id, asked.getStringExtra(MainActivity.EXTRA_ALERT))
    }

    /** Nobody should be able to wave this one off with a stray tap. */
    @Test
    fun aCryForHelpOffersHelp() {
        val crisis = Sample.chat.copy(verdict = Verdict(Label.HARASSMENT, .9, listOf(Policy.ENCOURAGES_SELF_HARM), Action.WARN, Source.MODEL))
        val help = note(crisis).actions.single()
        assertEquals("Get help", help.title)
        assertEquals("the page about it has the numbers", crisis.id, shadowOf(help.actionIntent).savedIntent.getStringExtra(MainActivity.EXTRA_ALERT))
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

    /**
     * Android takes two taps for the same one when only their extras differ. The widget's "Ask someone" and a family alert were
     * mixed up like that, and so were the widget itself and the phone's own island.
     */
    @Test
    fun noTapChangesWhereAnotherOneLeads() {
        val first = Doors.alert(app, "first")
        val second = Doors.alert(app, "second")
        if (android.os.Build.VERSION.SDK_INT >= 33) shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        FamilyNotes.show(app, Notice(RiskKind.SCAM, "Sam · 14:32"))
        FamilyNotes.show(app, Notice(RiskKind.THREAT, "Sam · 14:33"))
        val onIsland = PhoneIsland(app).notification(Note.of(Sample.bank, "WhatsApp")).contentIntent
        // Every widget is drawn again after every check.
        val size = SizeF(320f, 150f)
        HomeWidget.views(app, size, Protection.On, 3)
        WeekWidget.views(app, size, Sample.week)
        ButtonsWidget.views(app, size)
        TipWidget.views(app, size, Tip.entries.first())
        Doors.alert(app, "first", ask = true)

        fun leads(tap: android.app.PendingIntent, extra: String) = shadowOf(tap).savedIntent.getStringExtra(extra)
        assertEquals("first", leads(first, MainActivity.EXTRA_ALERT))
        assertFalse(shadowOf(first).savedIntent.hasExtra(MainActivity.EXTRA_ASK))
        assertEquals("second", leads(second, MainActivity.EXTRA_ALERT))
        assertEquals("bank", leads(onIsland, MainActivity.EXTRA_ALERT))
        val family = app.getSystemService(NotificationManager::class.java).activeNotifications.map { it.notification.contentIntent }
        assertEquals(setOf("Sam · 14:32", "Sam · 14:33"), family.map { leads(it, MainActivity.EXTRA_LINE) }.toSet())
        assertTrue(family.none { shadowOf(it).savedIntent.hasExtra(MainActivity.EXTRA_ASK) })
    }
}
