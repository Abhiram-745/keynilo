package app.safetykeyboard.family

import android.content.Context
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.safetykeyboard.graph
import java.util.concurrent.TimeUnit

/** What families do while the app is closed. For somebody without a family, none of it is ever started. */
object FamilyWork {
    private const val LOOK = "family_look"
    private const val LOOK_NOW = "family_look_now"
    private const val LOOK_SETTINGS = "family_look_settings"
    internal const val KIND = "kind"
    internal const val AT = "at"
    internal const val ME = "me"
    internal const val NOW = "now"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Every 15 minutes, which is the most that Android allows. A phone that is fast asleep takes longer. */
    fun follow(context: Context, family: Family?) {
        val guarding = family?.guarding == true
        val work = WorkManager.getInstance(context)
        if (guarding) work.enqueueUniquePeriodicWork(LOOK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<LookWorker>(15, TimeUnit.MINUTES).setConstraints(online).build())
        else work.cancelUniqueWork(LOOK)
        // A member who lets guardians change settings. That is in no hurry, and opening the app looks as well.
        if (family?.guarding == false && family.mine?.settings != null) {
            work.enqueueUniquePeriodicWork(LOOK_SETTINGS, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<LookWorker>(1, TimeUnit.HOURS).setConstraints(online).build())
        } else work.cancelUniqueWork(LOOK_SETTINGS)
    }

    fun lookNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(LOOK_NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<LookWorker>().setConstraints(online).setInputData(workDataOf(NOW to true))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS).soon().build())
    }

    /** Waits for a connection if there is none, and tries again if the server does not answer. [me] is who got the message: somebody else may be signed in by then. */
    fun raise(context: Context, kind: RiskKind, at: String, me: String) {
        WorkManager.getInstance(context).enqueue(
            OneTimeWorkRequestBuilder<RaiseWorker>().setConstraints(online).setInputData(workDataOf(KIND to kind.id, AT to at, ME to me))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).soon().build(),
        )
    }

    /** Before Android 12, urgent work needs a notification of its own. There, ordinary work starts as fast. */
    private fun OneTimeWorkRequest.Builder.soon() = apply { if (Build.VERSION.SDK_INT >= 31) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST) }
}

class LookWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val families = applicationContext.graph.families
        val trouble = families.lookForAlerts()
        when (trouble) {
            null -> FamilyNotes.working(applicationContext)
            Trouble.SIGNED_OUT -> if (families.current()?.guarding == true) FamilyNotes.stopped(applicationContext)
            else -> Unit
        }
        // Somebody rang, so there is something to see. That should not wait for the next quarter of an hour.
        val again = inputData.getBoolean(FamilyWork.NOW, false) && trouble != null && trouble != Trouble.SIGNED_OUT && runAttemptCount < TRIES
        return if (again) Result.retry() else Result.success()
    }

    private companion object {
        const val TRIES = 5   // spread over about eight minutes
    }
}

class RaiseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val kind = RiskKind.of(inputData.getString(FamilyWork.KIND)) ?: return Result.failure()
        val at = inputData.getString(FamilyWork.AT) ?: return Result.failure()
        return try {
            applicationContext.graph.families.raise(kind, at, inputData.getString(FamilyWork.ME))
            FamilyNotes.working(applicationContext)
            Result.success()
        } catch (e: FamilyException) {
            if (e.trouble == Trouble.SIGNED_OUT) FamilyNotes.stopped(applicationContext)
            if (e.trouble != Trouble.SIGNED_OUT && runAttemptCount < TRIES) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val TRIES = 8   // spread over about two hours
    }
}
