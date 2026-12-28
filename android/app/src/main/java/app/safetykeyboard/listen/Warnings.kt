package app.safetykeyboard.listen

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import app.safetykeyboard.advice.Advice
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.connect.Doors
import app.safetykeyboard.connect.NoteReceiver
import app.safetykeyboard.data.Alert
import app.safetykeyboard.graph

/** Our own "take a moment" notification. It never repeats the message text or the sender's name. */
object Warnings {
    private const val CHANNEL = "warnings"
    private const val QUIET = "warnings_quiet"

    /** Android 13 and later ask the person first. */
    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Whether a banner can really come up: Android can also be told to hide all of ours, or only this kind. */
    fun heard(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return allowed(context) && manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** [quiet] when the island is already saying it: then this only waits in the list, without a banner or a sound. */
    fun show(context: Context, alert: Alert, quiet: Boolean = false) {
        if (!allowed(context)) return   // the alert is still on the home screen, and the keyboard still speaks up
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                if (quiet) QUIET else CHANNEL, if (quiet) "Heads-ups shown on the island" else "Heads-ups",
                if (quiet) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = if (quiet) "The same note, waiting quietly in the list" else "A gentle note when a message looks risky"
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        // Android does not let a background service open a screen by itself, so the person taps to see why.
        val open = Doors.alert(context, alert.id)
        val advice = Advice.forIncoming(alert.verdict, context.graph.settings.audience)
        val channel = if (quiet) QUIET else CHANNEL
        // Which app it was in and what it does, then the first thing to do. The rest is one tap away, on the page about this alert.
        val why = "${ChatApps.displayName(alert.app, context)}: ${Explain.about(alert.verdict)}."
        val whole = (listOf(why) + advice.steps.take(2)).joinToString("\n")
        val hidden = base(context, channel).setContentTitle("Keynilo has a note for you").build()   // all that the lock screen says
        val notification = base(context, channel)
            .setLargeIcon(shield(context, careful = !advice.calm))
            .setContentTitle(advice.title)
            .setContentText(why)
            .setStyle(Notification.BigTextStyle().bigText(whole))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addExtras(Bundle().apply { putString(MainActivity.EXTRA_ALERT, alert.id) })
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(hidden)
            .apply { NoteReceiver.buttons(context, alert).forEach(::addAction) }
            .build()
        manager.notify(alert.app.hashCode(), notification)   // one per app, so a flood of messages is still one note
    }

    /** Only when the note is about this alert. By now it may be about a newer one from the same app. */
    fun dismiss(context: Context, alert: Alert) {
        context.graph.island.phone.hide(alert.id)
        val manager = context.getSystemService(NotificationManager::class.java)
        val shown = manager.activeNotifications.firstOrNull { it.tag == null && it.id == alert.app.hashCode() } ?: return
        if (shown.notification.extras.getString(MainActivity.EXTRA_ALERT) == alert.id) manager.cancel(shown.id)
    }

    /** Yellow for a warning. Green is for everything else, also for the lock screen, which gives nothing away. */
    internal fun shield(context: Context, careful: Boolean): Icon = Icon.createWithResource(context, if (careful) R.drawable.shield_careful else R.drawable.spot_shield)

    internal fun base(context: Context, channel: String = CHANNEL): Notification.Builder = Notification.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_shield_check)
        .setLargeIcon(shield(context, careful = false))
        .setColor(context.getColor(R.color.forest))
        .setCategory(Notification.CATEGORY_RECOMMENDATION)
}
