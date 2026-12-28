package com.nuance.app.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.nuance.app.MainActivity
import com.nuance.app.NuanceApplication
import com.nuance.app.R
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant

class DueThresholdWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_SYNC_FIRST = "sync_first"
        const val CHANNEL_ID = "nuance_due_threshold"
        const val NOTIFICATION_ID = 2002
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as? NuanceApplication ?: return Result.success()
        val container = app.container
        val settings = container.settingsStore.current()

        if (!settings.reminderEnabled) {
            ReminderScheduler.cancelDueThresholdNotification(applicationContext)
            ReminderScheduler.scheduleDueThresholdAt(applicationContext, enabled = false, triggerAt = null)
            return Result.success()
        }

        if (inputData.getBoolean(KEY_SYNC_FIRST, false) && container.tokenStore.hasToken.first()) {
            runCatching { container.repository.syncNow(refreshDueSchedule = false) }
        }

        val now = Instant.now()
        val decision = container.repository.evaluateDueAlert(now)

        if (!decision.breakdown.exceedsThreshold) {
            ReminderScheduler.cancelDueThresholdNotification(applicationContext)
        } else if (decision.shouldNotifyNow && canPostNotifications()) {
            // Another caller may replace this work at any time; the alert and its cooldown must land together.
            withContext(NonCancellable) {
                container.settingsStore.setLastDueAlertAt(now)
                postThresholdNotification(decision.breakdown)
            }
        }

        ReminderScheduler.scheduleDueThresholdAt(
            context = applicationContext,
            enabled = settings.reminderEnabled,
            triggerAt = decision.nextCheckAt,
        )
        return Result.success()
    }

    private fun canPostNotifications(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
        }

    private fun postThresholdNotification(breakdown: DueBreakdown) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Cảnh báo nhiều thẻ đến hạn",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Thông báo khi tổng số thẻ đến hạn (Từ vựng + Writing) vượt quá 5 thẻ."
        }
        manager.createNotificationChannel(channel)

        val openWriting = breakdown.vocabDue == 0 && breakdown.writingDue > 0
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, 1)
            putExtra(MainActivity.EXTRA_OPEN_WRITING, openWriting)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nuance_notif)
            .setContentTitle(DueNotificationEvaluator.formatAlertTitle(breakdown))
            .setContentText(DueNotificationEvaluator.formatAlertBody(breakdown))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
    }
}
