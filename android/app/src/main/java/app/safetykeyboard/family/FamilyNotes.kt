package app.safetykeyboard.family

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import app.safetykeyboard.MainActivity
import app.safetykeyboard.listen.Warnings

/** The notification on a guardian's phone: the kind of risk, a name and a time. There is nothing more to show. */
object FamilyNotes {
    private const val CHANNEL = "family"

    private const val STOPPED = "stopped"

    fun show(context: Context, notice: Notice) =
        post(context, notice.key, notice.kind.title, notice.line, "Safety Keyboard has a family alert")

    /** This phone was signed out without anybody asking for it. Said once: silence would look like good news. */
    fun stopped(context: Context) {
        val prefs = prefs(context)
        if (prefs.getBoolean(STOPPED, false) || !Warnings.allowed(context)) return
        prefs.edit { putBoolean(STOPPED, true) }
        post(context, STOPPED.hashCode(), "Family alerts have stopped", "Tap to sign in again.", "Safety Keyboard has a note for you")
    }

    /** The server knows us, so the next time is worth a word again. */
    fun working(context: Context) {
        val prefs = prefs(context)
        if (!prefs.getBoolean(STOPPED, false)) return
        prefs.edit { remove(STOPPED) }
        context.getSystemService(NotificationManager::class.java).cancel(CHANNEL, STOPPED.hashCode())
    }

    private fun prefs(context: Context) = context.getSharedPreferences("family_notes", Context.MODE_PRIVATE)

    private fun post(context: Context, id: Int, title: String, text: String, locked: String) {
        if (!Warnings.allowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Family alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When a high-risk message reaches somebody in your family"
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        val open = PendingIntent.getActivity(
            context, 3, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_FAMILY, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val hidden = Warnings.base(context, CHANNEL).setContentTitle(locked).build()
        manager.notify(
            CHANNEL, id,
            Warnings.base(context, CHANNEL).setContentTitle(title).setContentText(text).setContentIntent(open)
                .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(hidden).build(),
        )
    }
}
