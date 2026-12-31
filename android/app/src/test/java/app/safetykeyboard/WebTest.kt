package app.safetykeyboard

import android.app.Notification
import android.app.role.RoleManager
import android.os.Build
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Settings as Android
import android.service.notification.StatusBarNotification
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.detect.Danger
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.FreshSites
import app.safetykeyboard.detect.KnownSites
import app.safetykeyboard.detect.LinkInspector
import app.safetykeyboard.detect.Popups
import app.safetykeyboard.listen.MessageListenerService
import app.safetykeyboard.web.Browsers
import app.safetykeyboard.web.LinkActivity
import app.safetykeyboard.web.LinkGuard
import app.safetykeyboard.web.PageGuard
import app.safetykeyboard.web.StopActivity
import app.safetykeyboard.web.Trusted
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Links before they open, and pages that are up to something. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])
class WebTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val settings get() = app.graph.settings
    private val door = ComponentName(app, LinkActivity::class.java)

    @Before
    fun aPhoneWithTwoBrowsers() {
        Android.Global.putFloat(app.contentResolver, Android.Global.ANIMATOR_DURATION_SCALE, 0f)
        Trusted.clear()
        settings.onboarded = true
        for (id in listOf(CHROME, FIREFOX)) {
            val name = ComponentName(id, "$id.Main")
            shadowOf(app.packageManager).addActivityIfNotPresent(name)
            shadowOf(app.packageManager).addIntentFilterForActivity(name, IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("http")
                addDataScheme("https")
            })
        }
        settings.browser = FIREFOX
        settings.checkLinks = true
    }

    private fun tapped(link: String): ActivityScenario<LinkActivity> {
        app.packageManager.setComponentEnabledSetting(door, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        return ActivityScenario.launch(Intent(app, LinkActivity::class.java).setAction(Intent.ACTION_VIEW).setData(link.toUri()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    private fun next(): Intent? = shadowOf(app).nextStartedActivity
    private fun wait(text: String) = rule.waitUntil(PATIENCE) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    // ── Which links ───────────────────────────────────────────────────────────────────────────────

    @Test
    fun stopsAddressesThatDressUp() {
        val list = KnownSites.mark("reported-shop.example")
        KnownSites.use { list }
        for ((link, danger) in mapOf(
            "https://reported-shop.example/sale" to Danger.REPORTED,
            "https://www.pay.reported-shop.example" to Danger.REPORTED,
            "https://royalmail-redelivery.com/pay" to Danger.PRETENDS,
            "https://paypa1.com" to Danger.PRETENDS,
            "https://xn--pypal-4ve.com" to Danger.PRETENDS,
            "https://www.gov.uk.refund-desk.com/" to Danger.PRETENDS,
            "https://hmrcrefund.co.uk" to Danger.PRETENDS,
            "https://www.paypal.com@paypal-login.example/" to Danger.PRETENDS,
            "https://www.paypal.com@example.net/" to Danger.HIDDEN,
            "https://www.bbc.co.uk\\@paypal-login.com/" to null,   // a browser takes the backslash for a slash, and goes to the BBC
            "http://185.220.101.4/verify" to Danger.HIDDEN,
            "https://example.net/WhatsApp-Gold.apk" to Danger.APP,
        )) assertEquals(link, danger, LinkInspector.danger(link))
    }

    @Test
    fun leavesHonestAddressesAlone() {
        for (link in listOf(
            "https://www.paypal.com/signin", "https://login.microsoftonline.com/", "https://pineapple.com/account", "https://www.amazon.fr/gp/your-account", "https://track.dhl.de/",
            "https://www.google.com.au/", "https://microsoft.github.io/", "https://www.nationwidechildrens.org/support", "https://applebees.com/", "https://xn--mller-kva.de/login",
            "http://192.168.1.1/", "https://github.com/Abhiram-745/keynilo/releases/download/v1.6.0/Keynilo-1.6.0.apk", "https://bit.ly/3xyz99", "https://keynilo.vercel.app/join", "mailto:a@example.org", "", "https://",
        )) assertNull(link, LinkInspector.danger(link))
    }

    @Test
    fun theListInTheAppCanBeRead() {
        val file = File("src/main/assets/bad_sites.bin").readBytes()
        assertEquals(0, file.size % 5)
        assertTrue(file.size / 5 > 100_000)
        KnownSites.comeFrom(app)
        val marks = listOf(0, file.size / 5 / 2, file.size / 5 - 1).map { file.copyOfRange(it * 5, it * 5 + 5).toList() }
        assertEquals("sorted", marks, marks.sortedWith { a, b -> a.zip(b).map { (x, y) -> x.toUByte().compareTo(y.toUByte()) }.firstOrNull { it != 0 } ?: 0 })
        for (site in listOf("google.com", "bbc.co.uk", "gov.uk", "paypal.com", "nhs.uk", "vercel.app", "github.com", "youtube.com")) assertFalse(site, KnownSites.holds(site))
    }

    @Test
    fun aFetchedListTakesOverOnlyIfItIsWhole() {
        val shipped = File("src/main/assets/bad_sites.bin").readBytes()
        val today = (shipped.toList().chunked(5) + listOf(KnownSites.mark("new-today.example").toList())).sortedWith(Comparator { a, b -> java.util.Arrays.compareUnsigned(a.toByteArray(), b.toByteArray()) }).flatten().toByteArray()
        val withGoogle = (shipped.toList().chunked(5) + listOf(KnownSites.mark("google.com").toList())).sortedWith(Comparator { a, b -> java.util.Arrays.compareUnsigned(a.toByteArray(), b.toByteArray()) }).flatten().toByteArray()
        KnownSites.comeFrom(app)
        assertFalse(KnownSites.holds("new-today.example"))
        for ((why, broken) in mapOf("half of it" to today.copyOf(300_000), "cut off" to today.copyOf(today.size - 2), "a web page" to ByteArray(1_000_000) { 60 }, "a name everybody uses" to withGoogle)) {
            assertFalse(why, served(broken) { FreshSites.fetch(app, it) })
            assertFalse(why, FreshSites.file(app).exists())
        }
        assertFalse("not there", served(null) { FreshSites.fetch(app, it) })
        assertTrue(served(today) { FreshSites.fetch(app, it) })
        assertTrue("used at once", KnownSites.holds("new-today.example"))
        FreshSites.file(app).setLastModified(1)
        KnownSites.comeFrom(app)
        app.packageManager.getPackageInfo(app.packageName, 0).let { shadowOf(app.packageManager).installPackage(it.apply { lastUpdateTime = 5_000 }) }
        assertFalse("an update of the app brings a newer one", KnownSites.holds("new-today.example"))
    }

    @Test
    fun theListIsFetchedOnlyWhileSomethingIsChecked() {
        val jobs = app.getSystemService(android.app.job.JobScheduler::class.java)
        val settings = app.graph.settings
        settings.checkIncoming = false
        settings.checkLinks = false
        settings.checkPages = false
        FreshSites.follow(app)
        assertTrue(jobs.allPendingJobs.none { it.id == 5 })
        settings.checkLinks = true
        FreshSites.follow(app)
        assertTrue("Android has not agreed yet", jobs.allPendingJobs.none { it.id == 5 })
        shadowOf(app.getSystemService(RoleManager::class.java)).addAvailableRole(RoleManager.ROLE_BROWSER)
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_BROWSER)
        FreshSites.follow(app)
        assertEquals(24 * 60 * 60_000L, jobs.allPendingJobs.single { it.id == 5 }.intervalMillis)
        settings.checkLinks = false
        FreshSites.follow(app)
        assertTrue(jobs.allPendingJobs.none { it.id == 5 })
    }

    /** A server for one question. Null: it has no such file. */
    private fun served(file: ByteArray?, ask: (String) -> Boolean): Boolean = java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
        kotlin.concurrent.thread {
            server.accept().use { visitor ->
                visitor.getInputStream().bufferedReader().let { while (!it.readLine().isNullOrEmpty()) Unit }
                visitor.getOutputStream().run {
                    write("HTTP/1.1 ${if (file == null) "404 Not Found" else "200 OK"}\r\nContent-Length: ${file?.size ?: 0}\r\nConnection: close\r\n\r\n".toByteArray())
                    file?.let(::write)
                    flush()
                }
            }
        }
        ask("http://127.0.0.1:${server.localPort}/list")
    }

    @Test
    fun aReportedWebsiteInAMessageIsFlagged() {
        val list = KnownSites.mark("reported-shop.com")
        KnownSites.use { list }
        val verdict = LinkInspector.inspect("Look what I found: reported-shop.com/sale", Direction.INCOMING).verdict
        assertEquals(listOf("reported website"), verdict?.reasons)
        assertEquals("Links to a reported website", Explain.reasons(verdict!!).single().title)
    }

    // ── What happens to them ──────────────────────────────────────────────────────────────────────

    @Test
    fun aGoodLinkGoesStraightToTheUsualBrowser() {
        tapped("https://www.bbc.co.uk/news").use {
            val next = next()!!
            assertEquals(FIREFOX, next.`package`)
            assertEquals("https://www.bbc.co.uk/news", next.dataString)
            assertNull(next.component)
            assertEquals("no file is lent out along the way", 0, next.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    @Test
    fun aBrowserThatIsGoneIsReplacedByAnother() {
        settings.browser = "com.example.gone"
        tapped("https://www.bbc.co.uk/news").use { assertEquals(CHROME, next()?.`package`) }
    }

    @Test
    fun aBadLinkWaitsForASecondYes() {
        tapped("https://royalmail-redelivery.com/pay").use {
            wait("This may be a fake website")
            assertNull("nothing has opened", next())
            rule.onNodeWithText("royalmail-redelivery.com").assertExists()
            rule.onNodeWithText("Open it anyway").performClick()
            wait("Open it anyway?")
            assertNull("still nothing", next())
            rule.onNodeWithText("Open it").performClick()
            rule.waitForIdle()
            assertEquals("https://royalmail-redelivery.com/pay", next()?.dataString)
        }
        tapped("https://royalmail-redelivery.com/again").use { assertEquals("not asked twice", "https://royalmail-redelivery.com/again", next()?.dataString) }
    }

    @Test
    fun leavingItOpensNothing() {
        tapped("https://royalmail-redelivery.com/pay").use {
            wait("Don’t open it")
            rule.onNodeWithText("Don’t open it").performClick()
            rule.waitForIdle()
            assertNull(next())
        }
    }

    @Test
    fun switchedOffEverythingPasses() {
        settings.checkLinks = false
        tapped("https://royalmail-redelivery.com/pay").use { assertEquals(FIREFOX, next()?.`package`) }
    }

    @Test
    fun anInvitationStillReachesTheFamilyPage() {
        tapped("${BuildConfig.INVITE_URL}#K7M4XQ2P").use { assertEquals(MainActivity::class.java.name, next()?.component?.className) }
    }

    @Test
    fun kautionIsOnlyABrowserWhileItIsWanted() {
        val manager = app.packageManager
        val invitations = ComponentName(app, "app.safetykeyboard.InviteLink")
        // Android 10 turns down a browser whose manifest says "off", even after it was switched on.
        assertEquals("what the manifest says", Build.VERSION.SDK_INT == 29, manager.getActivityInfo(door, PackageManager.MATCH_DISABLED_COMPONENTS).enabled)
        LinkGuard.tidy(app)
        val shut = if (Build.VERSION.SDK_INT == 29) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        assertEquals("not offered to anybody who has not asked", shut, manager.getComponentEnabledSetting(door))
        shadowOf(app.getSystemService(RoleManager::class.java)).addAvailableRole(RoleManager.ROLE_BROWSER)
        LinkGuard.ask(app)
        settings.checkLinks = true
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, manager.getComponentEnabledSetting(door))
        assertEquals("one way in at a time", PackageManager.COMPONENT_ENABLED_STATE_DISABLED, manager.getComponentEnabledSetting(invitations))
        assertTrue(settings.browser in setOf(CHROME, FIREFOX))
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_BROWSER)
        LinkGuard.tidy(app)
        assertTrue(settings.checkLinks)
        shadowOf(app.getSystemService(RoleManager::class.java)).removeHeldRole(RoleManager.ROLE_BROWSER)
        LinkGuard.tidy(app)
        assertFalse(settings.checkLinks)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, manager.getComponentEnabledSetting(door))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, manager.getComponentEnabledSetting(invitations))
    }

    // ── Pages ─────────────────────────────────────────────────────────────────────────────────────

    @Test
    fun knowsFakeWarningsAndPrizes() {
        for (words in listOf(
            "WARNING!\nYour Samsung Galaxy is infected with (13) viruses!\nRemove viruses now or your SIM card will be damaged.",
            "Your phone has been hacked\nAll actions on the device are tracked by hackers. Click below to protect your device now\nOK",
            "Microsoft Security Alert. Trojan spyware detected. Do not close this window. Call support now on +44 800 000 0000",
            "(3) threats found. We have detected 3 viruses. Tap to clean your phone. 1 minute 42 seconds left",
            "Chrome\nYour battery is badly damaged by 4 viruses! Install the app now",
        )) assertEquals(words, Danger.SCARE, Popups.judge(words))
        for (words in listOf(
            "Congratulations! You've won an iPhone 17 Pro. Claim your prize now, only £1.95 shipping",
            "Dear Google user, you are the 1,000,000th visitor! Answer 3 quick questions to get a £500 gift card",
            "You have been selected! Spin the wheel to win",
            "Lucky visitor! Complete this short survey about Tesco",
        )) assertEquals(words, Danger.PRIZE, Popups.judge(words))
    }

    @Test
    fun leavesHonestPagesAlone() {
        for (words in listOf(
            "How to remove malware from your Android phone\nIf you think your phone may have a virus, restart it in safe mode and delete apps that you do not know.",
            "Congratulations to Priya and Tom on their wedding! Party starts at 7, five minutes from the station",
            "Order now for delivery tomorrow. Gift cards from £10. Buy now",
            "Flu virus found in 40% of samples. Get your jab: call your GP",
            "Your parcel is on its way. Track it now",
            "Battery saver is on. Your phone will last until 9 pm",
            "Weather: 12 degrees, rain at 15:00", "",
        )) assertNull(words, Popups.judge(words))
        val article = "Fake pop-ups say “Your phone is infected! Remove viruses now”. " + "They are adverts, and closing the page is enough. ".repeat(80)
        assertNull("a long article about them is no pop-up", Popups.judge(article))
    }

    @Test
    fun aWarningOverAPage() {
        ActivityScenario.launch<StopActivity>(StopActivity.about(app, Danger.SCARE, "clean-phone.example")).use {
            wait("This warning may be fake")
            rule.onNodeWithText("clean-phone.example").assertExists()
            rule.onNodeWithText("Stay anyway").performClick()
            wait("Stay on this page?")
            rule.onNodeWithText("Stay").performClick()
            rule.waitForIdle()
            assertTrue("clean-phone.example" in Trusted)
        }
    }

    /** What the person is told is what Android holds us to: these browsers, and no other app. */
    @Test
    fun onlyBrowsersAreSeen() {
        val xml = File("src/main/res/xml/page_guard.xml").readText()
        assertEquals(Browsers.ids, Regex("""packageNames="([^"]+)"""").find(xml)!!.groupValues[1].split(',').toSet())
        assertFalse("isAccessibilityTool" in xml || "canPerformGestures" in xml || "canRequestFilterKeyEvents" in xml || "canTakeScreenshot" in xml)
        val service = app.packageManager.getServiceInfo(ComponentName(app, PageGuard::class.java), 0)
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", service.permission)
        assertFalse(service.exported)
        assertFalse("off at first", settings.checkPages)
    }

    @Test
    fun aFakeWarningFromAWebsiteLeavesTheList() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val service = Robolectric.setupService(MessageListenerService::class.java)
        fun post(title: String, text: String) = service.onNotificationPosted(
            StatusBarNotification(CHROME, CHROME, 1, null, 10_000, 0, 0, Notification.Builder(app, "x").setContentTitle(title).setContentText(text).build(), Process.myUserHandle(), 0L),
        )
        fun alerts() = runBlocking { app.graph.alerts.loaded() }
        settings.checkIncoming = true
        post("Your phone is infected!", "Remove viruses now")
        assertEquals("not without the switch", 0, alerts().size)
        settings.checkPages = true
        post("BBC News", "Rail strikes called off")
        assertEquals(0, alerts().size)
        post("Your phone is infected!", "Remove viruses now")
        assertEquals(listOf("scare tactic"), alerts().single().verdict.reasons)
        assertNotNull(Explain.summary(alerts().single()))
    }

    private companion object {
        const val CHROME = "com.android.chrome"
        const val FIREFOX = "org.mozilla.firefox"
    }
}
