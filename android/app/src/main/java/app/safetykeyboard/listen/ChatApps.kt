package app.safetykeyboard.listen

import android.content.Context
import android.content.pm.PackageManager
import app.safetykeyboard.BuildConfig
import app.safetykeyboard.detect.RiskStore

/** The messaging apps we know how to watch. The manifest lists the same packages under <queries>. */
data class ChatApp(val id: String, val name: String, val howToBlock: String)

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

    private val test = ChatApp(RiskStore.TEST_APP, "Test messages from adb", "Test messages come from your computer, so there is nobody to block.")

    fun installed(context: Context): List<ChatApp> =
        known.filter { context.packageManager.has(it.id) } + if (BuildConfig.DEBUG) listOf(test) else emptyList()

    fun of(id: String): ChatApp? = (known + test).firstOrNull { it.id == id }

    fun nameOf(id: String): String = of(id)?.name ?: "your chat app"

    private fun PackageManager.has(id: String): Boolean = try {
        getApplicationInfo(id, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
