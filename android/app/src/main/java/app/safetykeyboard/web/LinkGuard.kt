package app.safetykeyboard.web

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
import app.safetykeyboard.R
import app.safetykeyboard.graph

/**
 * Checks a link before it opens. Android asks one app to open web links, and while this is on, that app is Kaution: it looks at
 * the address and hands it to the browser that the person had before. [LinkActivity] does that.
 *
 * It sees links that are tapped in other apps. It does not see what somebody taps or types inside a browser, or links that an app opens in
 * a browser of its own. Nobody is a browser by accident, so this door is locked in Android as well until it is wanted.
 */
object LinkGuard {
    private val link = Uri.Builder().scheme("https").authority("example.org").build()
    private fun door(context: Context) = ComponentName(context, LinkActivity::class.java)

    /** An invitation to a family usually leads straight to the app. With two doors to one app, Android would ask which one, so only one is open. */
    private fun invitations(context: Context) = ComponentName(context, "app.safetykeyboard.InviteLink")

    /** Android sends links to us. */
    fun chosen(context: Context): Boolean = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_BROWSER)

    /** Remembers the browser of today, and gives Android's own question whether we may be the one who opens links. */
    fun ask(context: Context): Intent {
        if (!chosen(context)) usual(context)?.let { context.graph.settings.browser = it }
        open(context, true)
        return context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_BROWSER)
    }

    /** Android's page with the app for each job. The only way there after two times "no", and the way back to another browser. */
    val defaultApps get() = Intent(ACTION_MANAGE_DEFAULT_APPS_SETTINGS)

    /** Another browser was chosen, here or in Android's settings. Then we are none any more. */
    fun tidy(context: Context) {
        if (chosen(context)) return
        context.graph.settings.checkLinks = false
        open(context, false)
    }

    private fun open(context: Context, on: Boolean) {
        fun set(name: ComponentName, on: Boolean) = context.packageManager.setComponentEnabledSetting(
            name, if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP,
        )
        val now = when (val state = context.packageManager.getComponentEnabledSetting(door(context))) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> context.resources.getBoolean(R.bool.link_door)
            else -> state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        if (on == now) return
        set(door(context), on)
        set(invitations(context), !on)
    }

    /** The browsers on this phone, without us. */
    fun browsers(context: Context): List<String> = context.packageManager.queryIntentActivities(view(link), PackageManager.MATCH_ALL)
        .filter { it.filter?.let { f -> f.countDataAuthorities() == 0 } != false }   // an app for one website is no browser
        .map { it.activityInfo.packageName }.distinct() - context.packageName

    private fun usual(context: Context): String? {
        val all = browsers(context)
        val now = context.packageManager.resolveActivity(view(link), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        return now?.takeIf { it in all } ?: CHROME.takeIf { it in all } ?: all.firstOrNull()
    }

    private fun view(link: Uri) = Intent(Intent.ACTION_VIEW, link).addCategory(Intent.CATEGORY_BROWSABLE)

    /** Hands the link on, just as it came. Never to ourselves, or it would go round in circles. False when there is no browser. */
    fun pass(from: LinkActivity, asked: Intent): Boolean {
        val all = browsers(from)
        val mine = from.graph.settings.browser
        for (browser in (listOf(mine).filter { it in all } + listOfNotNull(usual(from)) + all).distinct()) {
            // The extras say how the page should look inside the app that it came from. Of the flags, those that lend out files stay here.
            val next = Intent(asked).setAction(Intent.ACTION_VIEW).setComponent(null).setPackage(browser).addCategory(Intent.CATEGORY_BROWSABLE)
            next.selector = null
            next.clipData = null
            next.flags = asked.flags and Intent.FLAG_ACTIVITY_NEW_TASK
            try {
                from.startActivity(next)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return false
    }

    private const val CHROME = "com.android.chrome"
}
