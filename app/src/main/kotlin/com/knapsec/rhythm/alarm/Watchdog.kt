package com.knapsec.rhythm.alarm

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.knapsec.rhythm.RhythmApp
import java.util.concurrent.TimeUnit

/**
 * The safety net beneath every alarm.
 *
 * WorkManager is categorically unsuitable for firing the reminders themselves — its
 * minimum period is fifteen minutes, it is JobScheduler-backed, and Doze defers it. But
 * that is exactly what makes it right *here*: the watchdog does not need to be punctual,
 * only eventual. If every alarm mechanism fails, the user still gets their reminders
 * within fifteen minutes, marked late, instead of never.
 *
 * It is re-enqueued from `Application.onCreate` as well as from boot, so it survives
 * WorkManager's own database being cleared.
 */
class WatchdogWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RhythmApp ?: return Result.success()
        return try {
            app.container.syncer.sync(SyncReason.WATCHDOG)
            Result.success()
        } catch (t: Throwable) {
            // Retry rather than fail: a transient database lock must not silently
            // disable the last line of defence until the next reboot.
            Result.retry()
        }
    }
}

class Watchdog(private val context: Context) {

    fun ensureScheduled() {
        val request = PeriodicWorkRequestBuilder<WatchdogWorker>(15, TimeUnit.MINUTES)
            // No constraints at all. A reminder must not wait for a charger or a network
            // — especially a network, which this app never has permission to use.
            .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_NAME,
            // KEEP, not REPLACE: REPLACE would restart the fifteen-minute countdown on
            // every app launch, so a user who opens the app often would never see the
            // watchdog actually run.
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private companion object {
        const val UNIQUE_NAME = "rhythm-watchdog"
    }
}
