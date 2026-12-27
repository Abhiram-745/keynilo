package app.safetykeyboard.keep

import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import app.safetykeyboard.detect.FreshSites
import app.safetykeyboard.graph
import app.safetykeyboard.listen.MessageListenerService
import app.safetykeyboard.web.LinkGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps new messages being checked after the app is closed, after a restart of the phone and after an update.
 *
 * Android starts [MessageListenerService] by itself, but phones close apps to save power, and some do so as soon as the
 * app is swiped away. So [WatchService] tells Android that we are at work, and [WatchJob] looks every 15 minutes whether
 * that is still so. Some phones also need a switch that only the person can turn on: see [Phone].
 *
 * None of it runs unless the person has turned on the check of notifications.
 */
object Keep {
    private const val LOOK = 3   // 1 and 2 are the downloads, 5 is the list of websites
    private const val LOOK_SOON = 4
    private const val EVERY_MS = 15 * 60_000L   // the most often that Android allows
    private const val SOON_MS = 3_000L

    /** Android normally connects the listener within a second or two of the start. */
    private const val CONNECT_MS = 10_000L

    /** The person wants it, in our settings and in Android's. */
    fun wanted(context: Context): Boolean = context.graph.settings.checkIncoming &&
        context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener(context))

    /** Call this whenever something may have changed, or stopped. It does no harm to call it too often. */
    fun follow(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (!wanted(context)) {
            jobs.cancel(LOOK)
            jobs.cancel(LOOK_SOON)
            WatchService.stop(context)
            return
        }
        // Planning it again would start the quarter of an hour again too.
        if (jobs.getPendingJob(LOOK) == null) jobs.schedule(job(context, LOOK).setPeriodic(EVERY_MS).setPersisted(true).build())
        WatchService.start(context)
        context.graph.island.wake()
    }

    /** The app was swiped away. Some phones close it right after that, so have Android look again in a moment. */
    fun lookSoon(context: Context) {
        context.getSystemService(JobScheduler::class.java)
            .schedule(job(context, LOOK_SOON).setMinimumLatency(SOON_MS).setOverrideDeadline(3 * SOON_MS).build())
    }

    private fun job(context: Context, id: Int) = JobInfo.Builder(id, ComponentName(context, WatchJob::class.java))

    /** Gives Android the time to connect the listener, and then asks for it if that has not happened. */
    suspend fun mend(context: Context, patience: Long = CONNECT_MS) {
        if (MessageListenerService.connected.value) return
        delay(patience)
        if (!MessageListenerService.connected.value && wanted(context)) reconnect(context)
    }

    private fun reconnect(context: Context) {
        val listener = listener(context)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                // Android ignores a request for a listener that it believes to be connected. Letting go first makes it look again.
                NotificationListenerService.requestUnbind(listener)
                NotificationListenerService.requestRebind(listener)
            } else {
                // The same for earlier versions: Android connects a listener anew when it is switched off and on.
                val packages = context.packageManager
                packages.setComponentEnabledSetting(listener, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                packages.setComponentEnabledSetting(listener, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
            }
        } catch (_: RuntimeException) {   // the person has just switched it off. The next look is in 15 minutes
        }
    }

    private fun listener(context: Context) = ComponentName(context, MessageListenerService::class.java)
}

/** A look whether we are still at work. That Android starts this at all brings the app back, if the phone had closed it. */
class WatchJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        Keep.follow(this)
        work = CoroutineScope(Dispatchers.Default).launch {
            Keep.mend(this@WatchJob)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return false
    }
}

/** The phone was started, or the app was updated. Nobody has opened the app since. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Another app can send us anything, but not one of these two.
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Keep.follow(context)
            LinkGuard.tidy(context)
            FreshSites.follow(context)
        }
    }
}
