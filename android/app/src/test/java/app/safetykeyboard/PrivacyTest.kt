package app.safetykeyboard

import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.connect.CheckCopiedActivity
import app.safetykeyboard.ui.screens.licences
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The promises of the privacy screen, checked against the source. If one of these fails, the promise is what counts. */
@RunWith(RobolectricTestRunner::class)
class PrivacyTest {
    private val code = File("src/main/java").walk().filter { it.extension == "kt" }.associate { it.name to it.readText().withoutComments() }
    private val manifest = File("src/main/AndroidManifest.xml").readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")

    private fun String.withoutComments() = replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "").replace(Regex("(?m)(^|\\s)//.*$"), "")
    private fun filesWith(pattern: String) = code.filterValues { Regex(pattern).containsMatchIn(it) }.keys

    @Test
    fun onlyDownloadsAndFamiliesGoOnline() {
        assertTrue(code.size > 20)
        assertEquals("our own connections", setOf("ModelDownloader.kt", "Web.kt", "FreshSites.kt"), filesWith("""HttpURLConnection|openConnection|java\.net|Socket|WebView|okhttp|DownloadManager"""))
        assertEquals("the sign-in library goes online by itself, so one file holds it", setOf("ClerkAccount.kt"), filesWith("""com\.clerk"""))
        assertEquals("and so can Google's push service", setOf("GooglePush.kt"), filesWith("""com\.google\.(firebase|android\.gms)"""))
        assertEquals("the family server, and ntfy", setOf("SupabaseBackend.kt", "Ntfy.kt"), filesWith("""\bWeb\.(get|post)\("""))
        assertEquals("web pages open in the browser: the policy, where to get the ntfy app, a helpline's page, and a link that somebody tapped. PhoneItself opens none, it asks Android which app is a browser", setOf("PolicyPage.kt", "Push.kt", "Advice.kt", "LinkGuard.kt", "LinkActivity.kt", "PhoneItself.kt"), filesWith("ACTION_VIEW"))
        assertEquals("no address is hidden in the code", setOf("PolicyPage.kt", "Push.kt", "FamilyScreens.kt", "Advice.kt", "PhoneItself.kt"), filesWith("https?://"))
        for (name in listOf("safety.privacy.url", "safety.model.url", "vision.model.url", "vision.mmproj.url", "sites.list.url", "supabase.url", "ntfy.server.url", "family.invite.url")) {
            val address = File("../gradle.properties").readLines().single { it.startsWith("$name=") }.substringAfter('=')
            assertTrue("$name: empty, or a safe address: $address", address.isEmpty() || address.startsWith("https://"))
        }
    }

    /** What reads and writes messages, and what talks to the family server, know nothing of each other. A kind and a time are all that goes across. */
    @Test
    fun noMessageCanReachTheFamilyServer() {
        val family = File("src/main/java/app/safetykeyboard/family").listFiles()!!.associate { it.name to it.readText().withoutComments() }
        val messages = Regex("""app\.safetykeyboard\.(listen\.MessageListener|keyboard|data\.Alert|detect\.(SafetyPipeline|RiskStore|PreFilter))|highlights|\.text\b""")
        assertEquals(emptySet<String>(), family.filterValues { messages.containsMatchIn(it) }.keys)
        assertEquals("a verdict goes in at one place", setOf("RiskKind.kt", "Families.kt"), family.filterValues { "Verdict" in it }.keys)
        assertEquals("and only the listener hands one over", setOf("MessageListenerService.kt"), filesWith("""guardianAlerts\.about\("""))
        assertTrue("with nothing else", "guardianAlerts.about(verdict)" in code.getValue("MessageListenerService.kt"))
    }

    /** Websites that somebody opens are looked at and forgotten. Only a fake alert that a website sent is kept, like a flagged message. */
    @Test
    fun websitesAreNotKept() {
        val web = File("src/main/java/app/safetykeyboard/web").listFiles()!!.associate { it.name to it.readText().withoutComments() } + ("Popups.kt" to code.getValue("Popups.kt"))
        assertTrue(web.size >= 5)
        assertEquals(emptySet<String>(), web.filterValues { Regex("""graph\.(alerts|stats|famil|guardian)|Vault|\bFile\(|Families|Web\.|SafetyPipeline""").containsMatchIn(it) }.keys)
    }

    /** The clipboard can hold anything. One place reads it, after a tap, and no other app can set that off. */
    @Test
    fun theClipboardIsOnlyReadWhenAsked() {
        assertEquals(setOf("Given.kt"), filesWith("""ClipboardManager|LocalClipboard|primaryClip"""))
        assertEquals(setOf("CheckActivity.kt", "PracticeScreens.kt"), filesWith("""Given\.copied\("""))
        // On the page to check a message, only the Paste button does it.
        val page = code.getValue("PracticeScreens.kt")
        assertEquals(1, Regex("""Given\.copied\(""").findAll(page).count())
        assertEquals(listOf("fun paste()", "onClick = ::paste)"), Regex("""(fun |onClick = ::)paste\b[()]*""").findAll(page).map { it.value }.toList())
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        assertFalse(app.packageManager.getActivityInfo(android.content.ComponentName(app, CheckCopiedActivity::class.java), 0).exported)
    }

    /** Everybody near the phone can see the island, so its words come from a fixed list. Not from the message, and not from its sender. */
    @Test
    fun theIslandNeverRepeatsAMessage() {
        val island = File("src/main/java/app/safetykeyboard/island").listFiles()!!.associate { it.name to it.readText().withoutComments() }
        assertTrue(island.size >= 4)
        assertEquals(emptySet<String>(), island.filterValues { Regex("""alert\??\.(text|from)\b|Families|guardian|Web\b""").containsMatchIn(it) }.keys)
    }

    @Test
    fun nothingIsLogged() {
        assertEquals(emptySet<String>(), filesWith("""\bLog\.|println|printStackTrace|Timber"""))
        val native = File("src/main/cpp").listFiles { f -> f.extension == "cpp" }!!.joinToString { it.readText() }
        assertFalse("the bridge never logs a prompt or an answer", Regex("""__android_log_print\([^;]*(prompt|text|out|piece)""").containsMatchIn(native))
    }

    @Test
    fun theManifestAsksForNothingExtra() {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        val asked = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions!!.map { it.removePrefix("android.permission.") }.toSet()
        val ours = setOf("INTERNET", "ACCESS_NETWORK_STATE", "RUN_USER_INITIATED_JOBS", "POST_NOTIFICATIONS", "VIBRATE", "SYSTEM_ALERT_WINDOW")
        val afterClosing = setOf("FOREGROUND_SERVICE", "FOREGROUND_SERVICE_SPECIAL_USE", "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS")   // keep/
        val inTheBackground = setOf("WAKE_LOCK", "RECEIVE_BOOT_COMPLETED")   // a look every 15 minutes, also after a restart: keep/, and WorkManager for families
        assertEquals("libraries included", ours + afterClosing + inTheBackground + "com.google.android.c2dm.permission.RECEIVE" + "${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION", asked)
        assertEquals("one service sees the screen, and only browsers: WebTest.onlyBrowsersAreSeen", setOf("PageGuard.kt"), filesWith("""AccessibilityService\b|rootInActiveWindow"""))
        assertEquals(1, Regex("BIND_ACCESSIBILITY_SERVICE").findAll(manifest).count())
        assertTrue("""android:allowBackup="false"""" in manifest)
        assertTrue("cleartextTrafficPermitted=\"false\"" in File("src/main/res/xml/network_security.xml").readText())
    }

    /** Google's push service would like to start with the app. It may only do so for guardians. */
    @Test
    fun googleHearsNothingFromSomebodyWhoIsNoGuardian() {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PROVIDERS)
        assertFalse(info.providers.orEmpty().any { "firebase" in it.name.lowercase() })
        assertEquals("nothing has started it", 0, com.google.firebase.FirebaseApp.getApps(app).size)
        val data = app.packageManager.getApplicationInfo(app.packageName, PackageManager.GET_META_DATA).metaData
        assertFalse(data.getBoolean("firebase_messaging_auto_init_enabled", true))
        assertFalse(data.getBoolean("delivery_metrics_exported_to_big_query_enabled", true))
    }

    /** Without this one the sign-in library crashes the app as soon as somebody signs in, and that went out with six versions. */
    @Test
    fun theSignInLibraryFindsItsProviderButNobodyElseDoes() {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        val name = ComponentName(app, "com.clerk.api.sharedsession.SharedSessionSyncProvider")
        val provider = app.packageManager.getProviderInfo(name, PackageManager.MATCH_DISABLED_COMPONENTS)
        assertFalse(provider.exported)
        assertFalse(provider.enabled)
    }

    @Test
    fun noTrackersAreBuiltIn() {
        val build = File("build.gradle.kts").readLines().filter { "exclude(" !in it }.joinToString("\n").lowercase()
        for (name in listOf("firebase-analytics", "analytics", "crashlytics", "sentry", "play-services", "facebook")) assertFalse(name, name in build)
        // A library could bring one along. If it did, its classes would be here.
        for (name in listOf("com.google.firebase.analytics.FirebaseAnalytics", "com.google.android.gms.measurement.AppMeasurement", "com.google.firebase.crashlytics.FirebaseCrashlytics", "io.sentry.Sentry", "com.facebook.FacebookSdk", "com.google.android.gms.ads.identifier.AdvertisingIdClient")) {
            assertTrue(name, runCatching { Class.forName(name, false, javaClass.classLoader) }.isFailure)
        }
    }

    /** docs/privacy-page/index.html is what everybody else gets to read. tools/privacy_page.py makes it. */
    @Test
    fun thePolicyAndItsPageSayTheSame() {
        fun words(text: String) = Regex("[A-Za-z0-9@./'-]+").findAll(text).map { it.value.trim('.', '-', '/') }.filter { it.isNotEmpty() }.toList()
        val policy = File("../../docs/PRIVACY_POLICY.md").readText().replace(Regex("\\]\\(https://[^)]+\\)"), "").replace(Regex("(?m)^#+ |^\\|[-|]+\\|$|[*|\\[\\]]"), " ")
        val page = File("../../docs/privacy-page/index.html").readText().substringAfter("<main>").substringBefore("</main>")
            .replace(Regex("</?(strong|em|a)\\b[^>]*>"), "").replace(Regex("<[^>]+>"), " ").replace("&gt;", ">").replace("&amp;", "&")
        assertEquals("run tools/privacy_page.py", words(policy), words(page))
        val contact = File("../gradle.properties").readLines().single { it.startsWith("safety.contact.email=") }.substringAfter('=')
        assertTrue(contact in policy)
    }

    @Test
    fun everyLicenceIsThere() {
        for (licence in licences) assertTrue(licence.file, File("src/main/assets/licences/${licence.file}").readText().length > 1_000)
    }
}
