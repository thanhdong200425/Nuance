package com.nuance.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val WORK_DAILY_REMINDER = "nuance_daily_review_reminder"
    const val WORK_BACKGROUND_SYNC = "nuance_background_sync"

    fun scheduleDaily(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ) {
        val wm = WorkManager.getInstance(context)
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
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun enqueueSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_BACKGROUND_SYNC,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }
}
