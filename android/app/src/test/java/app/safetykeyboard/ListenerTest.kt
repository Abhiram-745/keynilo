package app.safetykeyboard

import android.app.Notification
import android.app.NotificationManager
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.SafetyClassifier
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.listen.MessageListenerService
import app.safetykeyboard.listen.Warnings
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows.shadowOf

/** Notifications in, alerts out. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])   // the oldest that we support, and a recent one
class ListenerTest {
    private val context = ApplicationProvider.getApplicationContext<TestApp>()
    private var service = Robolectric.setupService(MessageListenerService::class.java)
    private val settings get() = context.graph.settings
    private val shown get() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
    private val scam = "Hi mum new number, send £300 today please"

    @Before
    fun consent() {
        RiskStore.clearAll()
        settings.checkIncoming = true
        settings.watchedApps = setOf(CHAT)
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun post(n: Notification, app: String = CHAT, uid: Int = 10_000, at: Long = 0) {
        @Suppress("DEPRECATION")
        service.onNotificationPosted(StatusBarNotification(app, app, 1, null, uid, 0, 0, n, Process.myUserHandle(), at))
    }

    private fun plain(text: String, from: String = "07700 900482") = Notification.Builder(context, "x").setContentTitle(from).setContentText(text).build()

    private fun chat(vararg messages: Pair<String?, String>) = Notification.Builder(context, "x").setStyle(
        Notification.MessagingStyle(Person.Builder().setName("Me").build()).also { style ->
            messages.forEachIndexed { i, (from, text) -> style.addMessage(text, i.toLong(), from?.let { Person.Builder().setName(it).build() }) }
        },
    ).build()

    /** The check runs in the background, so give it a moment. */
    private fun checked(count: Int) {
        val end = System.currentTimeMillis() + 5_000
        while (context.graph.stats.week.value.last().checked < count && System.currentTimeMillis() < end) Thread.sleep(10)
        assertEquals(count, context.graph.stats.week.value.last().checked)
        Thread.sleep(150)
    }

    private fun alerts() = runBlocking { context.graph.alerts.loaded() }

    @Test
    fun allMessagesProtectsUnknownEmailAndChatApps() {
        val proton = "ch.protonmail.android"
        val slack = "com.slack"
        val email = Notification.Builder(context, "mail")
            .setCategory(Notification.CATEGORY_EMAIL)
            .setContentTitle("HMRC <help84@gmail.com>")
            .setSubText("Urgent tax refund")
            .setContentText("Tap here to confirm your details today")
            .build()
        post(email, proton)
        checked(1)
        assertEquals(proton, alerts().single().app)
        assertTrue("spoofed sender" in alerts().single().verdict.reasons)

        post(chat("Sam" to scam).apply { }, slack)
        checked(2)
        assertEquals(setOf(proton, slack), alerts().map { it.app }.toSet())
    }

    @Test
    fun dealingWithAnOldAlertLeavesTheNewerOneStanding() {
        post(plain(scam))
        checked(1)
        post(plain("Your bank account is locked. Send us the 6-digit code now", from = "07700 900111"))
        checked(2)
        val (newer, older) = alerts()
        Warnings.dismiss(context, older)
        RiskStore.settle(older.id)
        assertEquals("the note is about the newer one", 1, shown.size)
        assertEquals(newer.id, RiskStore.get(CHAT)?.alertId)
        Warnings.dismiss(context, newer)
        RiskStore.settle(newer.id)
        assertTrue(shown.isEmpty())
        assertNull(RiskStore.get(CHAT))
    }

    @Test
    fun noisyCategoriesAndSkippedAppsAreIgnored() {
        val music = Notification.Builder(context, "m").setCategory(Notification.CATEGORY_TRANSPORT).setContentText(scam).build()
        val progress = Notification.Builder(context, "p").setCategory(Notification.CATEGORY_PROGRESS).setContentText(scam).build()
        val ongoing = Notification.Builder(context, "o").setCategory(Notification.CATEGORY_MESSAGE).setOngoing(true).setContentText(scam).build()
        post(music, "com.spotify.music")
        post(progress, "com.example.downloader")
        post(ongoing, "org.example.chat")
        settings.skippedApps = setOf("ch.protonmail.android")
        post(Notification.Builder(context, "e").setCategory(Notification.CATEGORY_EMAIL).setContentText(scam).build(), "ch.protonmail.android")
        Thread.sleep(300)
        assertEquals(0, context.graph.stats.week.value.last().checked)
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun inboxStyleEmailLinesAreChecked() {
        val inbox = Notification.Builder(context, "mail")
            .setCategory(Notification.CATEGORY_EMAIL)
            .setContentTitle("Inbox")
            .setStyle(Notification.InboxStyle().addLine("Normal note from Sam").addLine(scam))
            .build()
        post(inbox, "org.thunderbird.android")
        checked(2)
        assertEquals("org.thunderbird.android", alerts().single().app)
        assertEquals(scam, alerts().single().text)
    }

    @Test
    fun mailPreviewNeedsConsent() {
        val mail = "com.google.android.gm"
        settings.checkAllMessages = false
        post(plain(scam), mail)
        checked(0)
        settings.watchedApps = setOf(mail)
        post(plain(scam), mail)
        checked(1)
        assertEquals(mail, alerts().single().app)
    }

    @Test
    fun aScamBecomesAnAlertAndAHeadsUp() {
        post(plain(scam))
        checked(1)
        val alert = alerts().single()
        assertEquals(scam, alert.text)
        assertEquals("07700 900482", alert.from)
        assertEquals(alert.id, RiskStore.get(CHAT)?.alertId)
        val note = shown.single()
        val words = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT).joinToString { note.extras.getCharSequence(it).toString() }
        assertFalse("the heads-up repeats the message", "300" in words || "07700" in words)
        assertNotNull(note.publicVersion)
        assertEquals(alert.id, shadowOf(note.contentIntent).savedIntent.getStringExtra(MainActivity.EXTRA_ALERT))
    }

    @Test
    fun aSafeMessageIsCountedAndForgotten() {
        post(plain("see you at four, bring snacks"))
        checked(1)
        assertTrue(alerts().isEmpty())
        assertTrue(shown.isEmpty())
        assertNull(RiskStore.get(CHAT))
    }

    @Test
    fun nothingIsReadWithoutConsent() {
        settings.checkIncoming = false
        post(plain(scam))
        settings.checkIncoming = true
        settings.checkAllMessages = false
        post(plain(scam), app = "com.other.app")
        Thread.sleep(300)
        assertEquals(0, context.graph.stats.week.value.last().checked)
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun theSameNotificationTwiceIsCheckedOnce() {
        post(chat("Mum" to "hello love"))
        post(chat("Mum" to "hello love"))
        post(chat("Mum" to "hello love", "Mum" to "dinner at six"))
        checked(2)
    }

    @Test
    fun ourOwnMessagesAreLeftAlone() {
        post(chat(null to scam))
        post(chat("Dan" to "ok see you", null to scam))
        checked(1)
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun aRestartDoesNotFlagTheSameMessageAgain() {
        post(chat("Dan" to scam))
        checked(1)
        context.graph.alerts.mark(alerts().single().id, AlertState.FINE)
        service = Robolectric.setupService(MessageListenerService::class.java)
        post(chat("Dan" to scam, "Dan" to "are you there?"))
        checked(2)
        assertEquals(AlertState.FINE, alerts().single().state)
    }

    /** Phones close apps, and a check with the model takes a while. */
    @Test
    fun aMessageOnlyCountsAsLookedAtOnceItWasChecked() {
        val answer = kotlinx.coroutines.CompletableDeferred<Unit>()
        slowly(answer)
        val start = settings.listenedUntil
        post(plain(scam), at = start + 1_000)
        Thread.sleep(200)
        post(plain("see you at four"), at = start + 2_000)
        Thread.sleep(200)
        assertTrue("the first one is not done", settings.listenedUntil < start + 1_000)
        answer.complete(Unit)
        checked(2)
        assertEquals(start + 2_000, settings.listenedUntil)
    }

    @Test
    fun switchingOffCountsForAMessageThatIsBeingChecked() {
        val answer = kotlinx.coroutines.CompletableDeferred<Unit>()
        slowly(answer)
        post(plain(scam))
        Thread.sleep(200)
        settings.checkIncoming = false
        answer.complete(Unit)
        Thread.sleep(300)
        assertTrue(alerts().isEmpty())
        assertTrue(shown.isEmpty())
    }

    private fun slowly(answer: kotlinx.coroutines.CompletableDeferred<Unit>) = SafetyPipeline.use(
        SafetyPipeline(PreFilter(asset("prefilter_rules.json"), asset("safety_net.json")), object : SafetyClassifier {
            override suspend fun classify(clean: String, direction: Direction): Verdict {
                answer.await()
                return certain.classify(clean, direction)
            }
        }, { settings.carefulness }, true),
    )

    @Test
    fun aGroupSummaryIsSkipped() {
        post(Notification.Builder(context, "x").setContentText(scam).setGroup("g").setGroupSummary(true).build())
        Thread.sleep(300)
        assertEquals(0, context.graph.stats.week.value.last().checked)
    }

    // ── What the phone itself says ────────────────────────────────────────────────────────────────────

    private fun preinstalled(app: String, itsOwnApp: Boolean = false, browser: Boolean = false, byThePhonesMaker: Boolean = false) {
        val packages = shadowOf(context.packageManager)
        val key = arrayOf(Signature("abcd"))
        @Suppress("DEPRECATION")
        if (byThePhonesMaker) packages.installPackage(PackageInfo().apply { packageName = "android"; signatures = key })
        packages.installPackage(PackageInfo().apply {
            packageName = app
            @Suppress("DEPRECATION")
            if (byThePhonesMaker) signatures = key
            applicationInfo = ApplicationInfo().apply { packageName = app; flags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_INSTALLED }
        })
        val page = ComponentName(app, "$app.Main")
        if (itsOwnApp || browser) packages.addActivityIfNotPresent(page)
        if (itsOwnApp) packages.addIntentFilterForActivity(page, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER); addCategory(Intent.CATEGORY_DEFAULT) })
        if (browser) packages.addIntentFilterForActivity(page, IntentFilter(Intent.ACTION_VIEW).apply { addCategory(Intent.CATEGORY_DEFAULT); addCategory(Intent.CATEGORY_BROWSABLE); addDataScheme("https") })
    }

    /** Everything is checked, by a model that calls everything a scam. */
    private fun suspicious() {
        settings.checkEverything = true
        settings.carefulness = Carefulness.CAREFUL
        SafetyPipeline.use(SafetyPipeline(PreFilter(asset("prefilter_rules.json"), asset("safety_net.json")), certain, { settings.carefulness }, true))
    }

    @Test
    fun thePhoneItselfIsNotAScam() {
        suspicious()
        preinstalled("com.android.systemui")
        preinstalled("com.miui.securitycenter", itsOwnApp = true, byThePhonesMaker = true)
        post(plain("SIM card removed. Mobile network unavailable until you restart.", from = "Android System"), "com.android.systemui")
        post(plain("Your phone will turn off soon", from = "Battery low"), "com.miui.securitycenter")
        post(plain("USB debugging connected", from = "Android System"), "android", uid = Process.SYSTEM_UID)
        Thread.sleep(300)
        assertEquals("not even read", 0, context.graph.stats.week.value.last().checked)
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun whoeverOnlyLooksLikeThePhoneIsChecked() {
        suspicious()
        val fake = "System alert: your phone has 4 viruses. Clean it now"
        preinstalled("com.mi.globalbrowser", browser = true, byThePhonesMaker = true)   // passes on what websites say
        preinstalled("com.android.stk")                                                // and this one what the network sends
        preinstalled("com.example.offers", itsOwnApp = true)                           // an app like any other, although it came with the phone
        preinstalled("com.android.systemui")
        post(plain(fake, from = "Android System"), "com.mi.globalbrowser")
        post(plain(fake, from = "Android System"), "com.android.stk")
        post(plain(fake, from = "Android System"), "com.example.offers")
        post(plain(fake, from = "Android System"), "com.android.battery.cleaner")   // not known to Android as a part of the phone
        post(plain("$fake: phone-fix.top/scan", from = "Android System"), "com.android.systemui")
        checked(5)
        assertEquals(5, alerts().size)
    }

    // ── Families ──────────────────────────────────────────────────────────────────────────────────────

    /** A model that is certain, a member of a family, and the work in the background done at once. */
    private fun inFamily(shares: Boolean) = runBlocking {
        SafetyPipeline.use(SafetyPipeline(PreFilter(asset("prefilter_rules.json"), asset("safety_net.json")), certain, { settings.carefulness }, true))
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        context.server.family = Shahs.seenBy(Shahs.sam.copy(shares = shares), Shahs.priya, Shahs.sam.copy(shares = shares))
        context.graph.families.refresh()
        context.server.calls.clear()
    }

    private fun asset(name: String) = context.assets.open(name).bufferedReader().readText()
    private val certain = object : SafetyClassifier {
        override suspend fun classify(clean: String, direction: Direction) = Verdict(Label.FINANCIAL, .95, listOf("asks for money"), Action.BLOCK_AND_PAUSE, Source.MODEL)
    }

    /** Android waits for a connection before it starts the work. */
    private fun online() {
        val work = WorkManager.getInstance(context)
        val waiting = work.getWorkInfos(WorkQuery.fromStates(WorkInfo.State.ENQUEUED)).get()
        for (job in waiting) WorkManagerTestInitHelper.getTestDriver(context)!!.setAllConstraintsMet(job.id)
    }

    @Test
    fun guardiansHearAboutAScamButNotWhatItSaid() {
        inFamily(shares = true)
        post(chat("Dan" to scam))
        checked(1)
        online()
        val sent = context.server.calls.single()
        assertTrue(sent, Regex("""raise scam \d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(Z|[+-]\d\d:\d\d)""").matches(sent))
        post(chat("Dan" to scam, "Dan" to "are you there? send the £300 now"))
        checked(2)
        online()
        assertEquals("not twice in ten minutes", 1, context.server.calls.size)
    }

    @Test
    fun guardiansHearNothingFromSomebodyWhoSaidNo() {
        inFamily(shares = false)
        post(chat("Dan" to scam))
        checked(1)
        online()
        assertEquals(1, alerts().size)
        assertEquals(emptyList<String>(), context.server.calls)
    }

    private companion object {
        const val CHAT = "com.whatsapp"
    }
}
