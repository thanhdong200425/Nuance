package com.nuance.app.worker

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val WORK_DAILY_REMINDER = "nuance_daily_review_reminder"
    const val WORK_BACKGROUND_SYNC = "nuance_background_sync"
    const val WORK_DUE_THRESHOLD_PERIODIC = "nuance_due_threshold_periodic"
    const val WORK_DUE_THRESHOLD_EXACT = "nuance_due_threshold_exact"

    /**
     * @param replaceExisting pass `false` when nothing has changed (e.g. process start). WorkManager may
     * have started this process precisely to deliver today's reminder, and `REPLACE` would move it to
     * tomorrow.
     */
    fun scheduleDaily(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        replaceExisting: Boolean = true,
    ) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!enabled) {
            wm.cancelUniqueWork(WORK_DAILY_REMINDER)
            return
        }

        val now = LocalDateTime.now()
        val targetTime = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        var nextRun = now.with(targetTime)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        val delayMillis = Duration.between(now, nextRun).toMillis().coerceAtLeast(60_000L)

        val request = OneTimeWorkRequestBuilder<ReviewReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        wm.enqueueUniqueWork(
            WORK_DAILY_REMINDER,
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun schedulePeriodicDueCheck(
        context: Context,
        enabled: Boolean,
    ) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!enabled) {
            wm.cancelUniqueWork(WORK_DUE_THRESHOLD_PERIODIC)
            wm.cancelUniqueWork(WORK_DUE_THRESHOLD_EXACT)
            cancelDueThresholdNotification(context)
            return
        }

        val request = PeriodicWorkRequestBuilder<DueThresholdWorker>(2, TimeUnit.HOURS)
            .setInputData(workDataOf(DueThresholdWorker.KEY_SYNC_FIRST to true))
            .build()

        wm.enqueueUniquePeriodicWork(
            WORK_DUE_THRESHOLD_PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    /**
     * @param replaceExisting pass `false` when nothing has changed (e.g. process start). WorkManager may
     * have started this process precisely to run the pending check, and `REPLACE` would cancel it.
     */
    fun scheduleDueThresholdAt(
        context: Context,
        enabled: Boolean,
        triggerAt: Instant?,
        replaceExisting: Boolean = true,
    ) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!enabled || triggerAt == null) {
            wm.cancelUniqueWork(WORK_DUE_THRESHOLD_EXACT)
            return
        }

        val delayMillis = Duration.between(Instant.now(), triggerAt).toMillis().coerceAtLeast(60_000L)
        val request = OneTimeWorkRequestBuilder<DueThresholdWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(DueThresholdWorker.KEY_SYNC_FIRST to true))
            .build()

        wm.enqueueUniqueWork(
            WORK_DUE_THRESHOLD_EXACT,
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun cancelDueThresholdNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(DueThresholdWorker.NOTIFICATION_ID)
        }
    }

    fun enqueueSync(context: Context) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .build()
        wm.enqueueUniqueWork(
            WORK_BACKGROUND_SYNC,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }
}
