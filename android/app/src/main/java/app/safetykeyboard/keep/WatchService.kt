package app.safetykeyboard.keep

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Does nothing itself. While it runs, Android counts the app as being in use, and shows a quiet notification that says so.
 * The person can hide that notification in Android's settings, and the service goes on.
 */
class WatchService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // First of all, whatever happens next: Android closes an app that asks for this service and then shows nothing.
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(ID, note())
        } catch (_: RuntimeException) {   // Android brought us back by itself, and does not allow this now
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        if (!Keep.wanted(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch { Keep.mend(this@WatchService) }
        return START_STICKY   // when the phone needs the memory: come back once there is room
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (Keep.wanted(this)) Keep.lookSoon(this)
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        super.onDestroy()
    }

    private fun note(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Watching for messages", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows that Keynilo is at work while the app is closed"
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(this, ID, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield_check)
            .setColor(getColor(R.color.forest))
            .setContentTitle("Keynilo is looking out for you")
            .setContentText("New messages are checked on this phone")
            .setContentIntent(open)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setShowWhen(false)
            .build()
    }

    companion object {
        private const val CHANNEL = "watching"
        private const val ID = 0x3EE9   // the other notes use the hash of an app's name

        @Volatile internal var running = false
            private set

        fun start(context: Context) {
            if (running) return
            try {
                context.startForegroundService(Intent(context, WatchService::class.java))
            } catch (_: RuntimeException) {
                // From Android 12 on this is not always allowed while the app is closed. The listener works without it, and we try again later.
            }
        }

        /** Only when it has shown its notification: Android does not forgive a stop before that. If it is on its way, it finds out by itself. */
        fun stop(context: Context) {
            if (running) context.stopService(Intent(context, WatchService::class.java))
        }
    }
}
