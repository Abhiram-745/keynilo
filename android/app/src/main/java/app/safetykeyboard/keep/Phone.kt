package app.safetykeyboard.keep

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import app.safetykeyboard.advice.open

/** The switches of this phone that decide whether an app may go on after it was closed. */
object Phone {
    /** Also Redmi and Poco. Its system closes an app for good when it is swiped away, unless two switches of its own say otherwise. */
    val xiaomi: Boolean get() = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

    /** Android does not hold us back to save power. */
    fun unlimited(context: Context): Boolean = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /**
     * Xiaomi's "Background autostart". Null when the phone does not say: this is not an official way to ask, so any
     * version of its system may drop it.
     */
    @SuppressLint("PrivateApi")
    fun startsItself(context: Context): Boolean? = try {
        val answer = Class.forName("android.miui.AppOpsUtils").getDeclaredMethod("getApplicationAutoStart", Context::class.java, String::class.java)
            .apply { isAccessible = true }.invoke(null, context, context.packageName)
        when (answer) { 0 -> true; 1 -> false; else -> null }
    } catch (_: ReflectiveOperationException) {
        null
    } catch (_: RuntimeException) {
        null
    } catch (_: LinkageError) {
        null
    }

    /** Android asks the person with a box over our own page. */
    @SuppressLint("BatteryLife")   // Google Play allows this for few apps. This one is not there, and it cannot do its work without
    fun askForUnlimited(context: Context): Boolean =
        context.open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, ours(context))) || context.open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

    fun openAutostart(context: Context): Boolean =
        context.open(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))) || openAppInfo(context)

    fun openBatterySaver(context: Context): Boolean = context.open(
        Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
            .putExtra("package_name", context.packageName).putExtra("package_label", context.applicationInfo.loadLabel(context.packageManager).toString()),
    ) || openAppInfo(context)

    private fun openAppInfo(context: Context) = context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ours(context)))
    private fun ours(context: Context) = Uri.fromParts("package", context.packageName, null)
}
