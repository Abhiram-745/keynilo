package app.safetykeyboard

import app.safetykeyboard.ui.screens.licences
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The promises of the privacy screen, checked against the source. If one of these fails, the promise is what counts. */
class PrivacyTest {
    private val code = File("src/main/java").walk().filter { it.extension == "kt" }.associate { it.name to it.readText().withoutComments() }
    private val manifest = File("src/main/AndroidManifest.xml").readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")

    private fun String.withoutComments() = replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "").replace(Regex("(?m)(^|\\s)//.*$"), "")
    private fun filesWith(pattern: String) = code.filterValues { Regex(pattern).containsMatchIn(it) }.keys

    @Test
    fun onlyTheModelDownloadGoesOnline() {
        assertTrue(code.size > 20)
        assertEquals(setOf("ModelDownloader.kt"), filesWith("""HttpURLConnection|openConnection|java\.net|Socket|WebView|okhttp|DownloadManager"""))
        assertEquals("no other file opens a web page", setOf("PolicyPage.kt"), filesWith("""ACTION_VIEW|https?://"""))
        assertEquals("and that one only opens the policy", 1, Regex("ACTION_VIEW").findAll(code.getValue("PolicyPage.kt")).count())
        val address = File("../gradle.properties").readLines().single { it.startsWith("safety.privacy.url=") }.substringAfter('=')
        assertTrue("empty, or a safe address: $address", address.isEmpty() || address.startsWith("https://"))
    }

    @Test
    fun nothingIsLogged() {
        assertEquals(emptySet<String>(), filesWith("""\bLog\.|println|printStackTrace|Timber"""))
        val native = File("src/main/cpp").listFiles { f -> f.extension == "cpp" }!!.joinToString { it.readText() }
        assertFalse("the bridge never logs a prompt or an answer", Regex("""__android_log_print\([^;]*(prompt|text|out|piece)""").containsMatchIn(native))
    }

    @Test
    fun theManifestAsksForNothingExtra() {
        val permissions = Regex("""<uses-permission[^>]*android:name="android\.permission\.(\w+)"""").findAll(manifest).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("INTERNET", "ACCESS_NETWORK_STATE", "RUN_USER_INITIATED_JOBS", "POST_NOTIFICATIONS", "VIBRATE"), permissions)
        assertFalse("AccessibilityService" in manifest || "BIND_ACCESSIBILITY" in manifest)
        assertTrue("""android:allowBackup="false"""" in manifest)
        assertTrue("cleartextTrafficPermitted=\"false\"" in File("src/main/res/xml/network_security.xml").readText())
    }

    @Test
    fun noTrackersAreBuiltIn() {
        val build = File("build.gradle.kts").readText().lowercase()
        for (name in listOf("firebase", "analytics", "crashlytics", "sentry", "play-services", "facebook")) assertFalse(name, name in build)
    }

    @Test
    fun everyLicenceIsThere() {
        for (licence in licences) assertTrue(licence.file, File("src/main/assets/licences/${licence.file}").readText().length > 1_000)
    }
}
