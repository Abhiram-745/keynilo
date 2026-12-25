package app.safetykeyboard

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import app.safetykeyboard.connect.CheckCopiedActivity
import app.safetykeyboard.keyboard.Spoken
import app.safetykeyboard.data.Appearance
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.LlamaCppClassifier
import app.safetykeyboard.detect.NativeLlama
import app.safetykeyboard.detect.PreFilter
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.island.Fit
import app.safetykeyboard.island.Place
import app.safetykeyboard.model.ModelState
import app.safetykeyboard.ui.screens.SetupIntents
import java.io.File
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The parts that only a real Android can prove: the keyboard typing into a text box, a notification arriving
 * through the system, the Keystore, and the native library. The rest is tested without a phone.
 */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    private val tools = InstrumentationRegistry.getInstrumentation()
    private val app = tools.targetContext
    private val device = UiDevice.getInstance(tools)
    private val graph = app.graph
    private var usualKeyboard = ""

    @Before
    fun setUp() {
        steady { device.findObject(By.res("android", "aerr_wait"))?.click() }   // left from the start of a slow emulator
        shell("settings put secure show_ime_with_hard_keyboard 1")   // emulators say that they have a real keyboard
        usualKeyboard = shell("settings get secure default_input_method").trim()
        if (Build.VERSION.SDK_INT >= 33) tools.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        RiskStore.clearAll()
        runBlocking { graph.alerts.loaded() }
        graph.alerts.clear()
        with(graph.settings) {
            onboarded = true
            name = "Sam"
            checkIncoming = true
            checkOutgoing = true
            watchedApps = setOf(RiskStore.TEST_APP, app.packageName)
        }
    }

    @After
    fun putTheKeyboardBack() {
        if (usualKeyboard.contains('/')) shell("ime set $usualKeyboard")
        shell("cmd notification disallow_listener $LISTENER")
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(tools.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    private fun open(change: Intent.() -> Unit = {}) =
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).apply(change))

    private fun find(what: BySelector): UiObject2 {
        // Compose reports changes to real screen readers only, and this tool is not on that list. Without a push it
        // goes on seeing the letters after the keys have turned into numbers.
        val end = System.currentTimeMillis() + WAIT
        var found: UiObject2? = null
        while (found == null && System.currentTimeMillis() < end) {
            tools.uiAutomation.serviceInfo = tools.uiAutomation.serviceInfo   // empties its cache
            found = device.findObject(what)
            if (found == null) Thread.sleep(200)
        }
        if (found == null) picture("missing")
        assertNotNull("$what is not on the screen, but this is: ${if (found == null) onTheScreen() else ""}", found)
        return found!!
    }

    /** For the log of a failed run, which is easier to get at than its pictures. */
    private fun onTheScreen(): String = steady {
        device.findObjects(By.clazz(java.util.regex.Pattern.compile(".*"))).mapNotNull { thing ->
            (thing.text ?: thing.contentDescription)?.takeIf { it.isNotBlank() }?.let { "${thing.applicationPackage}: ${it.take(60)}" }
        }.distinct().joinToString()
    }

    /**
     * What we found can be redrawn before we look at it or tap it. Then nothing was read or tapped yet, so find it again.
     * Every tap and every look goes through here.
     */
    private fun <T> steady(look: () -> T): T {
        val end = System.currentTimeMillis() + 10_000
        while (true) try { return look() } catch (e: StaleObjectException) {
            if (System.currentTimeMillis() > end) throw e
            Thread.sleep(100)
        }
    }

    private fun tap(what: BySelector, holdMs: Long = 0) = steady { find(what).run { if (holdMs == 0L) click() else click(holdMs) } }

    private fun picture(name: String) {
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File) ?: app.getExternalFilesDir(null)!!
        device.takeScreenshot(File(folder.apply { mkdirs() }, "$name.png"))
    }

    @Test
    fun aSharedMessageIsCheckedOverTheOtherApp() {
        app.startActivity(Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(app.packageName).putExtra(Intent.EXTRA_TEXT, "Your bank account is locked. Send us the 6-digit code now or lose your money.").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        find(By.text("Asks for your bank code"))
        picture("quick check")
    }

    @Test
    fun copiedTextIsCheckedFromItsShortcut() {
        tools.runOnMainSync { app.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("", "Your bank account is locked. Send us the 6-digit code now or lose your money.")) }
        app.startActivity(Intent(app, CheckCopiedActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        find(By.text("Quick check"))
    }

    @Test
    fun everyTabOpens() {
        open()
        find(By.text("Hi Sam"))
        picture("1 home")
        for ((tab, words) in listOf("People" to "Add a person", "Help" to "Call Samaritans", "Settings" to "Check notifications")) {
            steady { tab(tab).click() }
            find(By.text(words))
            Thread.sleep(800)
            picture("2 ${tab.lowercase()}")
        }
    }

    /** The home screen has a People button too. The lowest one is the tab. */
    private fun tab(name: String): UiObject2 {
        find(By.text(name))
        return device.findObjects(By.text(name)).maxBy { it.visibleBounds.top }
    }

    /** Android may refuse to let an app come to the front, so this has to be seen on real Android. */
    @Test
    fun theAppComesBackFromAndroidsSettings() {
        shell("ime disable $KEYBOARD")
        open()
        tap(By.text("Tap to finish setting up"))
        tap(By.text("Open keyboard settings"))
        assertTrue("Android's settings open", device.wait(Until.gone(By.pkg(app.packageName)), WAIT))
        shell("ime enable $KEYBOARD")
        // Our page is back, or already has Android's list of keyboards over it. The page only opens that when it is in front.
        val end = System.currentTimeMillis() + WAIT
        // Seen once is enough: the list can open right after that, and then the page is behind it again.
        var back = false
        while (!back && System.currentTimeMillis() < end) {
            back = device.hasObject(By.text("Make it your keyboard"))
            if (!back && device.hasObject(By.pkg("android").text("Keynilo"))) device.pressBack()   // closes the list
            if (!back) Thread.sleep(500)
        }
        assertTrue("our page is not back, but this is: ${if (back) "" else onTheScreen()}", back)
    }

    @Test
    fun theTabBarCanBeDragged() {
        open()
        find(By.text("Hi Sam"))
        val (home, settings) = listOf("Home", "Settings").map { steady { tab(it).visibleCenter } }
        device.swipe(home.x, home.y, settings.x, settings.y, 60)
        find(By.text("Check notifications"))
        device.swipe(settings.x, settings.y, home.x, home.y, 60)
        find(By.text("Hi Sam"))
    }

    /** The two buttons in the setup open the right pages, and Android lists us on both. */
    @Test
    fun androidListsUsInSettings() {
        tools.runOnMainSync { SetupIntents.keyboardList(app) }
        find(By.pkg("com.android.settings").textContains("Keynilo"))   // and not our icon on the home screen
        Thread.sleep(800)
        picture("5 keyboard list")
        tools.runOnMainSync { SetupIntents.notificationAccess(app) }
        find(By.pkg("com.android.settings").textContains("Keynilo"))
        Thread.sleep(800)
        picture("6 notification access")
        device.pressHome()
    }

    /** Opens the page for checking a message, with [text] in the box and our keyboard under it. */
    private fun type(text: String) {
        shell("ime enable $KEYBOARD")
        shell("ime set $KEYBOARD")
        open {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        // Android can go back to its own keyboard just after it was told to use ours, while it changes the theme. That one
        // has a space bar too, so look for ours.
        for (attempt in 1..3) {
            tap(box)
            val end = System.currentTimeMillis() + 10_000
            while (System.currentTimeMillis() < end) {
                if (steady { device.findObject(ours("Space")) } != null) return
                Thread.sleep(300)
            }
            shell("ime set $KEYBOARD")
        }
        find(ours("Space"))
    }

    /** The text box of our own page. The app that was open before may have one too, and is still there for a moment. */
    private val box get() = By.clazz("android.widget.EditText").pkg(app.packageName)
    private fun ours(key: String) = By.desc(key).pkg(app.packageName)

    private fun typed(words: String) {
        val end = System.currentTimeMillis() + 5_000
        while (words() != words && System.currentTimeMillis() < end) Thread.sleep(100)
        assertEquals(words, words())
    }

    private fun words(): String = steady { find(box).text.orEmpty() }

    @Test
    fun everyKindOfKeyTypes() {
        type("Ok.")
        press("Space")
        press("y")   // a capital, because a sentence starts here
        press("e")
        press("s")
        typed("Ok. Yes")
        tap(By.desc("Shift"), 800)   // held down: caps lock
        press("a")
        press("b")
        typed("Ok. YesAB")
        press("Shift")
        press("Delete")
        press("Delete")
        press("Numbers and symbols")
        press("7")
        press("?")
        tap(By.desc(Spoken.of("£")), 800)   // held down: another currency
        typed("Ok. Yes7?€")
        press("Delete")
        typed("Ok. Yes7?")
        press("Emoji")
        tap(By.text("😀"))
        picture("7 emoji")
        typed("Ok. Yes7?😀")
        press("Delete")
        typed("Ok. Yes7?")
        press("Letters")
        press("Space")
        press("z")
        typed("Ok. Yes7? Z")
    }

    @Test
    fun wordsAreOfferedAndSlipsAreMended() {
        type("hi")
        press("Space")
        for (key in "tomor") press("$key")
        tap(By.desc("Suggestion, tomorrow"))
        typed("hi tomorrow ")
        for (key in "teh") press("$key")
        find(By.desc("Change to the"))
        picture("9 words")
        press("Space")
        typed("hi tomorrow the ")
        press("Delete")
        typed("hi tomorrow teh ")
    }

    @Test
    fun aFingerThatSlidesWritesAWord() {
        type("hi")
        slide("thanks")
        typed("hi thanks ")
        slide("morning")
        typed("hi thanks morning ")
        picture("10 slid words")
        press("Delete")
        typed("hi thanks ")
    }

    /** Not with the finger of UiDevice: that one waits after every move until the app has seen it. People do not wait for a slow phone. */
    private fun slide(word: String) {
        val keys = word.map { letter -> steady { find(key("$letter")).visibleCenter } }
        val landed = SystemClock.uptimeMillis()
        fun touch(action: Int, x: Float, y: Float) {
            val touch = MotionEvent.obtain(landed, SystemClock.uptimeMillis(), action, x, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
            assertTrue("a finger can touch the screen", tools.uiAutomation.injectInputEvent(touch, false))
            touch.recycle()
            Thread.sleep(8)
        }
        touch(MotionEvent.ACTION_DOWN, keys[0].x.toFloat(), keys[0].y.toFloat())
        for ((from, to) in keys.zipWithNext()) for (i in 1..12) touch(MotionEvent.ACTION_MOVE, from.x + (to.x - from.x) * i / 12f, from.y + (to.y - from.y) * i / 12f)
        touch(MotionEvent.ACTION_UP, keys.last().x.toFloat(), keys.last().y.toFloat())
    }

    @Test
    fun darkThemeReachesTheKeyboard() {
        shell("cmd uimode night yes")
        try {
            type("hi")
            Thread.sleep(800)
            picture("8 dark")
            // Android 10 and 11 can wait for the screen to go off before they change.
            if (Build.VERSION.SDK_INT >= 31) {
                val screen = tools.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
                val tray = screen.getPixel(3, steady { find(By.desc("Space")).visibleBounds.centerY() })
                assertTrue("the keyboard is dark", Color.luminance(tray) < .1f)
            }
        } finally {
            shell("cmd uimode night no")
        }
    }

    /** Chosen in our own settings, on a phone that is light. */
    @Test
    fun aDarkAppAndKeyboardOnALightPhone() {
        graph.settings.appearance = Appearance.DARK
        try {
            type("hi")
            Thread.sleep(1_500)   // the old colours fade away
            picture("11 dark by choice")
            val screen = tools.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
            assertTrue("the page is dark", Color.luminance(screen.getPixel(3, screen.height / 3)) < .1f)
            assertTrue("the keyboard is dark", Color.luminance(screen.getPixel(3, steady { find(ours("Space")).visibleBounds.centerY() })) < .1f)
        } finally {
            graph.settings.appearance = Appearance.SYSTEM
        }
    }

    @Test
    fun theKeyboardWarnsWhileTyping() {
        type("hi")
        for (key in " my pin is ") if (key == ' ') press("Space") else press("$key")
        press("Numbers and symbols")
        for (key in "4821") press("$key")
        find(By.text("Hold on a sec"))
        picture("3 keyboard warning")
        assertEquals("the words stay", "hi my pin is 4821", words().lowercase())
        // Android puts its own buttons below the keys, in a strip of 48 dp.
        val below = device.displayHeight - steady { find(By.desc("Space")).visibleBounds.bottom }
        assertTrue("only $below px below the keys", below >= 47 * android.content.res.Resources.getSystem().displayMetrics.density)
        tap(By.text("Clear reply"))
        tap(By.text("Put it back"))
        find(By.text("Hold on a sec"))
    }

    private fun key(face: String) = By.desc(java.util.regex.Pattern.compile("(capital )?" + java.util.regex.Pattern.quote(Spoken.of(face)), java.util.regex.Pattern.CASE_INSENSITIVE)).pkg(app.packageName)
    private fun press(face: String) = tap(key(face))

    @Test
    fun aNotificationBecomesAnAlert() {
        shell("cmd notification allow_listener $LISTENER")
        Thread.sleep(2_000)   // Android starts the listener a moment later
        val message = "Hi mum my phone broke, this is my new number. Can you send 300 pounds today?"
        val script = "cmd notification post -S messaging --conversation 'Unknown' --message 'Unknown:$message' demo2 x"
        val (output, input) = tools.uiAutomation.executeShellCommandRw("sh")
        ParcelFileDescriptor.AutoCloseOutputStream(input).use { it.write("$script\n".toByteArray()) }
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }

        val end = System.currentTimeMillis() + WAIT
        while (graph.alerts.items.value.none { it.text == message } && System.currentTimeMillis() < end) Thread.sleep(100)
        val alert = graph.alerts.items.value.firstOrNull { it.text == message }
        assertNotNull("no alert was saved", alert)
        open { putExtra(MainActivity.EXTRA_ALERT, alert!!.id) }
        find(By.text("Block sender"))
        Thread.sleep(800)
        picture("4 alert")
        val saved = File(app.filesDir, "vault").walk().filter { it.isFile }.joinToString { it.readText(Charsets.ISO_8859_1) }
        assertTrue("the history is on disk", saved.isNotEmpty())
        assertTrue("and cannot be read there", "phone broke" !in saved)
    }

    /** Over another app, in a window of its own. The pictures show where it sits next to the real clock and camera. */
    @Test
    fun theIslandOpensOverAnotherApp() {
        shell("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        graph.settings.island = true
        try {
            device.pressHome()
            Thread.sleep(1_500)
            assertTrue("Android allows it", graph.island.allowed)
            graph.island.example()
            Thread.sleep(500)
            picture("12 island, checking")
            find(By.text("Take a moment"))
            Thread.sleep(700)
            picture("13 island, speaking")
            tap(By.text("Got it"))
            val end = System.currentTimeMillis() + WAIT
            while (device.hasObject(By.text("Take a moment")) && System.currentTimeMillis() < end) Thread.sleep(100)
            assertTrue("it went away", !device.hasObject(By.text("Take a moment")))
            graph.settings.island = false
            val closed = System.currentTimeMillis() + WAIT
            while ("Keynilo island" in shell("dumpsys window windows") && System.currentTimeMillis() < closed) Thread.sleep(200)
            assertTrue("its window is closed as well", "Keynilo island" !in shell("dumpsys window windows"))
        } finally {
            graph.settings.island = false
            shell("appops set ${app.packageName} SYSTEM_ALERT_WINDOW default")
        }
    }

    /** Android can pretend to have other cameras, those of real phones as well. The island has to lie around each of them, on the real screen. */
    @Test
    fun theIslandFitsEveryCamera() {
        assumeTrue(Build.VERSION.SDK_INT >= 31)   // earlier ones only know a box around the camera
        val shapes = "com.android.internal.display.cutout.emulation"
        val phones = "com.android.internal.emulation"
        fun overlays() = shell("cmd overlay list android").lines().map { it.trim() }.filter { shapes in it || phones in it }
        val all = overlays()
        val names = all.map { it.substringAfter("] ") }
        val own = all.filter { it.startsWith("[x]") }.map { it.substringAfter("] ") }   // the camera of the emulator itself
        fun corner(left: Boolean) = { place: Place -> place.fit == Fit.Corner && place.left == left }
        val notch = { place: Place -> place.fit == Fit.Notch || place.fit == Fit.WideNotch }
        val middle = { place: Place -> place.fit == Fit.Around }
        val kinds = (mapOf("$shapes.hole" to corner(left = true), "$shapes.corner" to corner(left = false), "$shapes.double" to notch, "$shapes.tall" to notch) +
            listOf("pixel_6", "pixel_7", "pixel_8").associate { "$phones.$it" to middle }).filterKeys { it in names }
        assumeTrue("this phone can pretend", kinds.isNotEmpty())
        shell("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        try {
            for (name in own) shell("cmd overlay disable $name")
            for ((name, fits) in kinds) {
                val kind = name.substringAfterLast('.')
                // Now and then Android misses the switch, and its own display goes on with the old camera or with none. So ask again.
                for (attempt in 1..5) {
                    shell("cmd overlay enable $name")
                    Thread.sleep(3_000)   // the whole system draws itself again
                    val settled = System.currentTimeMillis() + 6_000
                    while (!fits(graph.island.place) && System.currentTimeMillis() < settled) Thread.sleep(500)
                    if (fits(graph.island.place)) break
                    shell("cmd overlay disable $name")
                    Thread.sleep(2_000)
                }
                device.pressHome()
                graph.settings.island = true
                tools.runOnMainSync { graph.island.wake() }
                Thread.sleep(2_000)
                val place = graph.island.place
                assertTrue("$kind is ${place.fit}: $place, but the display says ${app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).cutout}", fits(place))
                picture("14 island, $kind")
                if (place.canRest) assertBlackAround(kind, place)
                graph.island.example()
                find(By.text("Take a moment"))
                Thread.sleep(700)
                picture("14 island, $kind, speaking")
                val button = find(By.text("Got it")).visibleBounds
                assertTrue("$kind, $button: below the bar", button.top > place.bar.value * app.resources.displayMetrics.density)
                tap(By.text("Got it"))
                graph.settings.island = false
                Thread.sleep(1_500)
                shell("cmd overlay disable $name")
            }
        } finally {
            graph.settings.island = false
            for (name in kinds.keys) shell("cmd overlay disable $name")
            for (name in own) shell("cmd overlay enable $name")
            shell("appops set ${app.packageName} SYSTEM_ALERT_WINDOW default")
            Thread.sleep(2_000)
        }
        // The emulator of Android 12 only knows older Pixels, which have theirs on the left.
        if (Build.VERSION.SDK_INT >= 34) assertTrue("a camera in the middle was among them: $names", kinds.keys.any { it.startsWith(phones) })
    }

    /** An experiment, not to be merged: how often is the switch missed, and what makes Android look again? */
    @Test
    fun aaExperiment() {
        assumeTrue(Build.VERSION.SDK_INT >= 31)
        val shapes = "com.android.internal.display.cutout.emulation"
        fun overlays() = shell("cmd overlay list android").lines().map { it.trim() }.filter { "emulation" in it }
        val own = overlays().filter { it.startsWith("[x]") }.map { it.substringAfter("] ") }
        val names = listOf("hole", "corner", "double", "tall").map { "$shapes.$it" }.filter { n -> overlays().any { it.endsWith(n) } }
        fun now(): String { val c = app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).cutout; return "${c?.boundingRectTop?.toShortString()}/${c?.boundingRectBottom?.toShortString()}" }
        val said = mutableListOf<String>()
        try {
            for (name in own) shell("cmd overlay disable $name")
            Thread.sleep(2_000)
            for (round in 1..8) for (name in names) {
                shell("cmd overlay enable $name"); Thread.sleep(2_500)
                val first = now()
                device.sleep(); Thread.sleep(1_000); device.wakeUp(); shell("wm dismiss-keyguard"); Thread.sleep(1_500)
                said += "${name.substringAfterLast('.')} $first -> ${now()}"
                shell("cmd overlay disable $name"); Thread.sleep(1_000)
            }
        } finally {
            for (name in own) shell("cmd overlay enable $name")
            Thread.sleep(2_000)
        }
        throw AssertionError("EXPERIMENT " + said.groupingBy { it }.eachCount())
    }

    /** All the way round the camera, a little outside of it, there is nothing but the island. */
    private fun assertBlackAround(kind: String, place: Place) {
        val density = app.resources.displayMetrics.density
        val hole = place.hole!!
        val screen = tools.uiAutomation.takeScreenshot()
        val reach = (hole.width.value / 2 + 3) * density
        // A camera that touches the side takes the whole box: a phone has no screen there, so there is nothing to cover.
        val atTheSide = hole.x - hole.width / 2 < 1.dp || hole.x + hole.width / 2 > place.width - 1.dp
        val box = RectF((hole.x - hole.width / 2).value, (hole.y - hole.height / 2).value, (hole.x + hole.width / 2).value, (hole.y + hole.height / 2).value)
        for (turn in 0 until 360 step 30) {
            val angle = Math.toRadians(turn.toDouble())
            val x = (hole.x.value * density + reach * cos(angle)).roundToInt()
            val y = (hole.y.value * density + reach * sin(angle)).roundToInt()
            if (x !in 0 until screen.width || y !in 0 until screen.height) continue
            if (atTheSide && box.contains(x / density, y / density)) continue
            val color = screen.getPixel(x, y)
            assertTrue("$kind: ${Integer.toHexString(color)} at $x, $y, $place", Color.red(color) + Color.green(color) + Color.blue(color) < 30)
        }
    }

    @Test
    fun theEngineLoads() = assertTrue(NativeLlama.available)

    /** The whole path: download, check the hash, load, and answer. It needs 986 MB, so CI does it on one phone only. */
    @Test
    fun theModelArrivesAndDecides() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("model") == "true")
        shell("settings put global stay_on_while_plugged_in 7")
        open()
        find(By.text("Hi Sam"))
        tools.runOnMainSync { graph.model.start(allowMobileData = true) }
        val end = System.currentTimeMillis() + 15 * 60_000
        while (graph.model.status.value.let { it !is ModelState.Ready && it !is ModelState.Failed } && System.currentTimeMillis() < end) Thread.sleep(1_000)
        assertEquals(ModelState.Ready, graph.model.status.value)
        // The same pipeline as in the app, but patient: an emulator is many times slower than a phone.
        fun asset(name: String) = app.assets.open(name).bufferedReader().use { it.readText() }
        val model = LlamaCppClassifier(SafetyPipeline.modelFile(app), asset("safety.gbnf"), timeoutMs = 5 * 60_000, arrivedTimeoutMs = 10 * 60_000)
        val pipeline = SafetyPipeline(PreFilter(asset("prefilter_rules.json"), asset("safety_net.json")), model, { Carefulness.BALANCED }, true)
        val scam = runBlocking { pipeline.check("Hi mum, new number. Can you send £300 today please?", Direction.INCOMING) }
        assertEquals("the model answered, not the rules", Source.MODEL, scam.source)
        assertEquals(Label.FINANCIAL, scam.label)
    }

    private companion object {
        const val WAIT = 30_000L
        const val KEYBOARD = "app.safetykeyboard/.keyboard.SafetyKeyboardService"
        const val LISTENER = "app.safetykeyboard/app.safetykeyboard.listen.MessageListenerService"
    }
}
