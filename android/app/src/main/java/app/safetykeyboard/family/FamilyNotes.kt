package app.safetykeyboard.family

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.safetykeyboard.MainActivity
import app.safetykeyboard.listen.Warnings

/** The notification on a guardian's phone: the kind of risk, a name and a time. There is nothing more to show. */
object FamilyNotes {
    private const val CHANNEL = "family"

    fun show(context: Context, notice: Notice) {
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
        val hidden = Warnings.base(context, CHANNEL).setContentTitle("Safety Keyboard has a family alert").build()
        manager.notify(
            CHANNEL, notice.key,
            Warnings.base(context, CHANNEL).setContentTitle(notice.kind.title).setContentText(notice.line).setContentIntent(open)
                .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(hidden).build(),
        )
    }
}
