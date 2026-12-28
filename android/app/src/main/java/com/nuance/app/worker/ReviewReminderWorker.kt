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
import com.nuance.app.data.learn.DailyReviewSelector
import com.nuance.app.data.model.CardType
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ReviewReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? NuanceApplication ?: return Result.success()
        val container = app.container
        val settings = container.settingsStore.current()

        try {
            if (settings.reminderEnabled) {
                val now = Instant.now()
                val startOfDay = LocalDate.now()
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toString()

                val allCards = container.dao.getActiveCardsWithFsrs()
                val reviewedTodayIds = container.dao.observeReviewedCardIdsSince(startOfDay).first().toSet()
                val vocabCards = allCards.filter { CardType.fromApiValue(it.card.cardType) == CardType.VOCAB }
                val frameCards = allCards.filter { CardType.fromApiValue(it.card.cardType) == CardType.FRAME }
                val vocabIds = vocabCards.map { it.card.id }.toSet()
                val frameIds = frameCards.map { it.card.id }.toSet()

                val vocabSelection = DailyReviewSelector.select(
                    cards = vocabCards,
                    reviewedTodayCardIds = reviewedTodayIds.filter { it in vocabIds }.toSet(),
                    dailyCap = settings.dailyCap,
                    now = now,
                )
                val writingSelection = DailyReviewSelector.select(
                    cards = frameCards,
                    reviewedTodayCardIds = reviewedTodayIds.filter { it in frameIds }.toSet(),
                    dailyCap = settings.dailyCap,
                    now = now,
                )
                val breakdown = DueBreakdown(
                    vocabDue = vocabSelection.dueCardsForToday.size,
                    writingDue = writingSelection.dueCardsForToday.size,
                )

                if (breakdown.totalDue > 0 && canPostNotifications()) {
                    postGentleNotification(
                        breakdown = breakdown,
                        dailyCap = settings.dailyCap,
                    )
                }
            }
        } finally {
            // Reschedule for tomorrow at the user's configured time
            ReminderScheduler.scheduleDaily(
                context = applicationContext,
                enabled = settings.reminderEnabled,
                hour = settings.reminderHour,
                minute = settings.reminderMinute,
            )
        }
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

    private fun postGentleNotification(breakdown: DueBreakdown, dailyCap: Int) {
        val channelId = "nuance_daily_review"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "Nhắc ôn tập hàng ngày",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Một thông báo nhẹ nhàng mỗi ngày khi còn thẻ từ vựng hoặc Writing đến hạn."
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
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_nuance_notif)
            .setContentTitle("Nuance · Ôn nhẹ hôm nay")
            .setContentText(
                DueNotificationEvaluator.formatDailyBody(
                    breakdown = breakdown,
                    displayCount = breakdown.totalDue,
                    dailyCap = dailyCap,
                ),
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(2001, notification)
    }
}
