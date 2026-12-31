package app.safetykeyboard.family

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.content.edit
import app.safetykeyboard.MainActivity
import app.safetykeyboard.connect.Doors
import app.safetykeyboard.listen.Warnings

/** The notification on a guardian's phone: the kind of risk, a name and a time. There is nothing more to show. */
object FamilyNotes {
    private const val CHANNEL = "family"

    private const val STOPPED = "stopped"
    private const val CHANGED = "changed"

    fun show(context: Context, notice: Notice) =
        post(
            context, notice.key, about(notice.kind, notice.name),
            if (notice.kind == RiskKind.TEST) "Alerts reach this phone. Sent at ${notice.time}." else "At ${notice.time}. Tap to see what you can do.",
            "Kaution has a family alert", Doors.page(context, "family alert ${notice.kind.id} ${notice.line}") {
                putExtra(MainActivity.EXTRA_FAMILY, true)
                putExtra(MainActivity.EXTRA_KIND, notice.kind.id)
                putExtra(MainActivity.EXTRA_LINE, notice.line)
            },
        )

    /** On a member's phone: nobody changes anything there in secret. */
    fun changed(context: Context, who: String, changes: List<String>) = post(
        context, CHANGED.hashCode(), "$who changed your settings", "${changes.joinToString(". ")}. Tap to see or change back.", "Kaution has a note for you",
        Doors.page(context, "settings changed") { putExtra(MainActivity.EXTRA_TAB, MainActivity.SETTINGS) }, careful = false,
    )

    /** Whether a guardian would get to see it. */
    fun heard(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return Warnings.allowed(context) && manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Says who first, because that is what a guardian wants to know. It is about a message that somebody got, never about what they did, and we can be wrong. */
    fun about(kind: RiskKind, name: String) = when (kind) {
        RiskKind.SCAM -> "$name may have got a scam message"
        RiskKind.SECRECY -> "$name may have got a “keep this secret” message"
        RiskKind.THREAT -> "$name may have got a threatening or bullying message"
        RiskKind.DISTRESS -> "$name may have got a cry for help"
        RiskKind.TEST -> "$name sent a test alert"
    }

    /** This phone was signed out without anybody asking for it. Said once: silence would look like good news. */
    fun stopped(context: Context) {
        val prefs = prefs(context)
        if (prefs.getBoolean(STOPPED, false) || !Warnings.allowed(context)) return
        prefs.edit { putBoolean(STOPPED, true) }
        post(context, STOPPED.hashCode(), "Family alerts have stopped", "Tap to sign in again.", "Kaution has a note for you", Doors.page(context, "family") { putExtra(MainActivity.EXTRA_FAMILY, true) })
    }

    /** The server knows us, so the next time is worth a word again. */
    fun working(context: Context) {
        val prefs = prefs(context)
        if (!prefs.getBoolean(STOPPED, false)) return
        prefs.edit { remove(STOPPED) }
        context.getSystemService(NotificationManager::class.java).cancel(CHANNEL, STOPPED.hashCode())
    }

    private fun prefs(context: Context) = context.getSharedPreferences("family_notes", Context.MODE_PRIVATE)

    private fun post(context: Context, id: Int, title: String, text: String, locked: String, open: PendingIntent, careful: Boolean = true) {
        if (!Warnings.allowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Family alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When a high-risk message reaches somebody in your family"
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        val hidden = Warnings.base(context, CHANNEL).setContentTitle(locked).build()
        manager.notify(
            CHANNEL, id,
            Warnings.base(context, CHANNEL).setLargeIcon(Warnings.shield(context, careful)).setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open)
                .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(hidden).build(),
        )
    }
}
