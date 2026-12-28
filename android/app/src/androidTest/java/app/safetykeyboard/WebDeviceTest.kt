package app.safetykeyboard

import android.app.UiAutomation
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import app.safetykeyboard.web.LinkGuard
import app.safetykeyboard.web.PageGuard
import app.safetykeyboard.web.Trusted
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** What only a real Android can prove about websites: that it sends links to us, and that a page in Chrome can be read. */
@RunWith(AndroidJUnit4::class)
class WebDeviceTest {
    private val tools = InstrumentationRegistry.getInstrumentation()
    private val app = tools.targetContext
    private lateinit var device: UiDevice

    /** While a test looks at the screen, Android stops every service like ours, unless it is asked not to. */
    private val eyes: UiAutomation get() = tools.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)

    @Before
    fun setUp() {
        Configurator.getInstance().uiAutomationFlags = UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        device = UiDevice.getInstance(tools)
        app.graph.settings.onboarded = true
        Trusted.clear()
    }

    @After
    fun putItBack() {
        shell("settings delete secure enabled_accessibility_services")
        shell("cmd role remove-role-holder android.app.role.BROWSER ${app.packageName}")
        app.graph.settings.checkPages = false
        LinkGuard.tidy(app)
        Configurator.getInstance().uiAutomationFlags = 0
    }

    private fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(eyes.executeShellCommand(command)).bufferedReader().use { it.readText() }

    private fun shows(text: String) {
        val there = device.wait(Until.hasObject(By.text(text)), WAIT)
        if (!there) picture("missing on the web")
        assertTrue("“$text” is not on the screen", there)
    }

    private fun picture(name: String) {
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File) ?: app.getExternalFilesDir(null)!!
        device.takeScreenshot(File(folder.apply { mkdirs() }, "$name.png"))
    }

    private fun open(link: String) = app.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    @Test
    fun aTappedLinkComesToUsFirst() {
        LinkGuard.ask(app)
        app.graph.settings.checkLinks = true
        val answer = shell("cmd role add-role-holder android.app.role.BROWSER ${app.packageName}")
        val end = System.currentTimeMillis() + WAIT
        while (!LinkGuard.chosen(app) && System.currentTimeMillis() < end) Thread.sleep(200)
        if (!LinkGuard.chosen(app)) fail("Android does not take us for a browser: $answer\n${shell("dumpsys role")}\n${shell("logcat -d -t 300 -s RoleManagerService RoleControllerServiceImpl Role RequestRole PackageManager")}")
        open("https://royalmail-redelivery.com/pay")
        shows("This may be a fake website")
        picture("bad link")
        device.findObject(By.text("Don’t open it")).click()
        assertTrue(device.wait(Until.gone(By.text("Don’t open it")), WAIT))
    }

    @Test
    fun aFakeWarningInChromeIsStopped() {
        assumeTrue("Chrome is on this phone", CHROME in LinkGuard.browsers(app))
        val site = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            try {
                while (true) site.accept().use { visitor ->
                    visitor.getInputStream().bufferedReader().readLine()
                    val page = "<html><meta name=viewport content='width=device-width'><title>Alert</title><h1>Your phone is infected with 13 viruses!</h1><p>Do not close this page.</p><button>Remove viruses now</button></html>"
                    visitor.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: ${page.length}\r\nConnection: close\r\n\r\n$page".toByteArray())
                }
            } catch (_: SocketException) {   // closed at the end of the test
            }
        }
        site.use {
            app.graph.settings.checkPages = true
            shell("settings put secure enabled_accessibility_services ${app.packageName}/${PageGuard::class.java.name}")
            shell("settings put secure accessibility_enabled 1")
            app.startActivity(Intent(Intent.ACTION_VIEW, "http://127.0.0.1:${site.localPort}/".toUri()).setPackage(CHROME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            // A new Chrome has questions of its own first.
            val end = System.currentTimeMillis() + 3 * WAIT
            while (System.currentTimeMillis() < end && !device.hasObject(By.text(TITLE))) {
                for (id in listOf("signin_fre_dismiss_button", "negative_button", "ack_button", "terms_accept")) device.findObject(By.res(CHROME, id))?.click()
                Thread.sleep(500)
            }
            shows(TITLE)
            picture("fake warning in Chrome")
            val leave = device.findObject(By.text("Leave this page"))
            assertNotNull(leave)
            leave.click()
            assertTrue("the page is gone", device.wait(Until.gone(By.textContains("infected with 13")), WAIT))
        }
    }

    private companion object {
        const val WAIT = 30_000L
        const val CHROME = "com.android.chrome"
        const val TITLE = "This warning may be fake"
    }
}
