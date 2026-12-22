package app.safetykeyboard.model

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
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/** Runs the model download, with the progress notification that Android requires for long downloads. */
class ModelDownloadJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stopped = AtomicBoolean(false)

    override fun onStartJob(params: JobParameters): Boolean {
        val model = graph.model
        val stop = AtomicBoolean(false).also { stopped = it }
        if (Build.VERSION.SDK_INT >= 34) showProgress(params, model.status.value)
        scope.launch {
            if (Build.VERSION.SDK_INT >= 34) {
                var shown = -1
                launch {
                    model.status.takeWhile { !stop.get() }.collect {
                        val percent = percent(it)
                        if (percent != shown && it.busy) showProgress(params, it)
                        shown = percent
                    }
                }
            }
            launch(Dispatchers.IO) {
                val again = model.work(stop::get)
                launch(Dispatchers.Main) {
                    if (!stop.getAndSet(true)) jobFinished(params, again)
                }
            }
        }
        return true
    }

    /** Lost network, or out of time. True asks Android to start it again when it can. */
    override fun onStopJob(params: JobParameters): Boolean {
        stopped.set(true)
        if (Build.VERSION.SDK_INT < 31) return !graph.model.paused   // Android 10 and 11 do not say why it stopped
        return params.stopReason != JobParameters.STOP_REASON_USER && params.stopReason != JobParameters.STOP_REASON_CANCELLED_BY_APP
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun percent(state: ModelState): Int = when (state) {
        is ModelState.Downloading -> (state.done * 100 / graph.model.spec.bytes).toInt()
        is ModelState.Verifying -> 100
        else -> 0
    }

    @RequiresApi(34)
    private fun showProgress(params: JobParameters, state: ModelState) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Smart checker download", NotificationManager.IMPORTANCE_LOW),
        )
        val percent = percent(state)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield_check)
            .setColor(getColor(R.color.forest))
            .setContentTitle(if (state is ModelState.Verifying) "Checking the download" else "Downloading the smart checker")
            .setContentText(if (state is ModelState.Downloading) "$percent%" else null)
            .setProgress(100, percent, state !is ModelState.Downloading)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
        setNotification(params, NOTIFICATION, notification, JOB_END_NOTIFICATION_POLICY_REMOVE)
    }

    private companion object {
        const val CHANNEL = "model"
        const val NOTIFICATION = 1001
    }
}
