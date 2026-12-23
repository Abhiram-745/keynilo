package app.safetykeyboard.ui

import android.content.Intent
import androidx.core.net.toUri
import app.safetykeyboard.BuildConfig

/**
 * The full privacy policy on the web, which Google Play wants linked in the app. The only web page that the app can open,
 * and it is the browser that goes online. The address is in gradle.properties. While it is empty, there is no link.
 */
object PolicyPage {
    val intent: Intent? get() = BuildConfig.PRIVACY_URL.takeIf { it.startsWith("https://") }?.let { Intent(Intent.ACTION_VIEW, it.toUri()) }

    /** An empty letter to us, in the person's own mail app. */
    val letter: Intent get() = Intent(Intent.ACTION_SENDTO, "mailto:${BuildConfig.CONTACT_EMAIL}".toUri()).putExtra(Intent.EXTRA_SUBJECT, "Safety Keyboard")
}
