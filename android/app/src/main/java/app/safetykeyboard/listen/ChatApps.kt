package app.safetykeyboard.listen

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.detect.RiskStore

/** The messaging apps we know best (block instructions, icons). Unknown message/email apps are also protected when "All messages & emails" is on. */
data class ChatApp(val id: String, val name: String, val howToBlock: String)

object NotificationFilter {
    val MESSAGE_CATEGORIES = setOf(Notification.CATEGORY_MESSAGE, Notification.CATEGORY_EMAIL, Notification.CATEGORY_SOCIAL)
    val NOISY_CATEGORIES = setOf(
        Notification.CATEGORY_CALL, Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_PROGRESS,
        Notification.CATEGORY_SERVICE, Notification.CATEGORY_ALARM, "stopwatch",
        Notification.CATEGORY_NAVIGATION, Notification.CATEGORY_STATUS, Notification.CATEGORY_EVENT,
        Notification.CATEGORY_REMINDER,
    )

    fun shouldCheck(
        pkg: String,
        ownPkg: String,
        flags: Int,
        category: String?,
        hasMessagingStyle: Boolean,
        knownApp: Boolean,
        watched: Boolean,
        checkAll: Boolean,
        everything: Boolean = false,
    ): Boolean {
        if (pkg == ownPkg || !watched) return false
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0 || (flags and Notification.FLAG_ONGOING_EVENT) != 0) return false
        if (category in NOISY_CATEGORIES) return false
        return knownApp || !checkAll || everything || hasMessagingStyle || category in MESSAGE_CATEGORIES
    }
}

object ChatApps {
    private const val FROM_MENU = "Open the chat, tap the three dots at the top, then choose "

    val mail = listOf(
        ChatApp("com.google.android.gm", "Gmail", "Open the email and use the menu beside the sender’s name to block them."),
        ChatApp("com.microsoft.office.outlook", "Outlook", "Open the email and use the message menu to report junk or phishing."),
        ChatApp("com.samsung.android.email.provider", "Samsung Email", "Open the email and use the menu to mark it as spam."),
    )

    val known = mail + listOf(
        ChatApp("com.google.android.apps.messaging", "Google Messages", FROM_MENU + "Details, then Block & report spam."),
        ChatApp("com.samsung.android.messaging", "Samsung Messages", FROM_MENU + "Block number."),
        ChatApp("com.whatsapp", "WhatsApp", FROM_MENU + "More, then Block."),
        ChatApp("com.whatsapp.w4b", "WhatsApp Business", FROM_MENU + "More, then Block."),
        ChatApp("com.facebook.orca", "Messenger", "Open the chat, tap the person’s name at the top, then choose Block."),
        ChatApp("com.instagram.android", "Instagram", "Open the chat, tap the person’s name at the top, then Options, then Block."),
        ChatApp("com.snapchat.android", "Snapchat", "Press and hold the person’s name, choose Manage Friendship, then Block."),
        ChatApp("com.discord", "Discord", "Tap the person’s picture, then the three dots, then Block."),
        ChatApp("org.telegram.messenger", "Telegram", "Open the chat, tap the person’s name at the top, then the three dots, then Block user."),
        ChatApp("org.thoughtcrime.securesms", "Signal", "Open the chat, tap the person’s name at the top, then choose Block."),
    )

    val knownIds: Set<String> = (known.map { it.id } + RiskStore.TEST_APP).toSet()

    private val test = ChatApp(RiskStore.TEST_APP, "Test messages from adb", "Test messages come from your computer, so there is nobody to block.")

    fun installed(context: Context): List<ChatApp> =
        known.filter { context.packageManager.has(it.id) } + if (BuildConfig.DEBUG) listOf(test) else emptyList()

    fun of(id: String): ChatApp? = (known + test).firstOrNull { it.id == id }

    fun nameOf(id: String): String = of(id)?.name ?: "your messaging app"

    fun displayName(id: String, context: Context): String {
        of(id)?.let { return it.name }
        return try {
            val info = context.packageManager.getApplicationInfo(id, 0)
            context.packageManager.getApplicationLabel(info).toString().takeIf { it.isNotBlank() } ?: "the app"
        } catch (_: PackageManager.NameNotFoundException) {
            "the app"
        }
    }

    private fun PackageManager.has(id: String): Boolean = try {
        getApplicationInfo(id, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
