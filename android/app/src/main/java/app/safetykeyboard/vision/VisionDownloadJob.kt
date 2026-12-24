package app.safetykeyboard.vision

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresApi
import app.safetykeyboard.MainActivity
import app.safetykeyboard.R
import app.safetykeyboard.graph
import app.safetykeyboard.model.ModelState
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/** Downloads the optional ~520 MiB screenshot vision helper in the background. */
class VisionDownloadJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stopped = AtomicBoolean(false)

    override fun onStartJob(params: JobParameters): Boolean {
        val vision = graph.vision
        val stop = AtomicBoolean(false).also { stopped = it }
        if (Build.VERSION.SDK_INT >= 34) showProgress(params, vision.status.value)
        scope.launch {
            if (Build.VERSION.SDK_INT >= 34) {
                var shown = -1
                launch {
                    vision.status.takeWhile { !stop.get() }.collect {
                        val percent = percent(it)
                        if (percent != shown && it.busy) showProgress(params, it)
                        shown = percent
                    }
                }
            }
            launch(Dispatchers.IO) {
                val again = vision.work(stop::get)
                launch(Dispatchers.Main) {
                    if (!stop.getAndSet(true)) jobFinished(params, again)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        stopped.set(true)
        if (Build.VERSION.SDK_INT < 31) return !graph.vision.paused
        return params.stopReason != JobParameters.STOP_REASON_USER && params.stopReason != JobParameters.STOP_REASON_CANCELLED_BY_APP
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun percent(state: ModelState): Int = when (state) {
        is ModelState.Downloading -> state.percent(graph.vision.totalBytes)
        is ModelState.Verifying -> 100
        else -> 0
    }

    @RequiresApi(34)
    private fun showProgress(params: JobParameters, state: ModelState) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Screenshot checker download", NotificationManager.IMPORTANCE_LOW),
        )
        val percent = percent(state)
        val open = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield_check)
            .setColor(getColor(R.color.forest))
            .setContentTitle(if (state is ModelState.Verifying) "Checking screenshot helper" else "Downloading screenshot helper")
            .setContentText(if (state is ModelState.Downloading) "$percent%" else null)
            .setProgress(100, percent, state !is ModelState.Downloading)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
        setNotification(params, NOTIFICATION, notification, JOB_END_NOTIFICATION_POLICY_REMOVE)
    }

    private companion object {
        const val CHANNEL = "vision"
        const val NOTIFICATION = 1002
    }
}
