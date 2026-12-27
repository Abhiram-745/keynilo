package app.safetykeyboard.listen

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Telephony
import androidx.core.net.toUri
import app.safetykeyboard.detect.TextNormaliser

/**
 * Tells what the phone says ("Your phone will turn off soon") from what others say through it. Read as a message, much of that
 * sounds like a threat, and the model takes it for one.
 *
 * Who posted a notice comes from Android, and no app can lie about it. A scam that only looks like a system message comes from
 * a browser, a chat or an app that somebody installed, so it is still checked.
 */
internal object PhoneItself {
    /** Messages of the network operator, or of whoever pretends to be one, and not the phone's own. */
    private val relays = setOf("com.android.stk", "com.android.stk2")
    private val money = Regex("""[£$€₹]\s?\d|\d\s?[£$€₹]""")

    fun says(context: Context, app: String, uid: Int, text: String): Boolean = !leadsAway(text) && isPart(context, app, uid)

    /** The phone has no reason to name a website, a number to ring or a price. Then it is checked, whoever posted it. */
    fun leadsAway(text: String): Boolean = TextNormaliser.clean(text).let { "<URL>" in it || "<PHONE>" in it } || money.containsMatchIn(text)

    private fun isPart(context: Context, app: String, uid: Int): Boolean {
        if (app in relays || app in ChatApps.knownIds) return false
        val packages = context.packageManager
        if (app == Telephony.Sms.getDefaultSmsPackage(context) || packages.opens(app, WEB_PAGE) || packages.opens(app, TEXT)) return false
        if (uid % PER_USER in 0 until Process.FIRST_APPLICATION_UID) return true
        val info = try {
            packages.getApplicationInfo(app, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return false
        }
        if (info.flags and ApplicationInfo.FLAG_SYSTEM == 0) return false   // somebody installed it
        // Came with the phone. The maker's own key, or nothing to open: a part of the phone. Otherwise an app like any other.
        return packages.checkSignatures("android", app) == PackageManager.SIGNATURE_MATCH || packages.getLaunchIntentForPackage(app) == null
    }

    private fun PackageManager.opens(app: String, intent: Intent) = resolveActivity(Intent(intent).setPackage(app), 0) != null

    /** Browsers show the notices of websites, and messaging apps those of anybody. */
    private val WEB_PAGE = Intent(Intent.ACTION_VIEW, "https://example.com".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
    private val TEXT = Intent(Intent.ACTION_SENDTO, "smsto:".toUri())

    private const val PER_USER = 100_000
}
