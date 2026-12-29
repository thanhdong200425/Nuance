package com.nuance.app

import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.local.NuanceDao
import org.robolectric.Shadows
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors

/** Installs a test WorkManager whose workers run on real background threads, as they do on a device. */
fun installThreadedTestWorkManager(context: Context): WorkManager {
    WorkManagerTestInitHelper.initializeTestWorkManager(
        context,
        Configuration.Builder()
            .setExecutor(Executors.newFixedThreadPool(4))
            .setTaskExecutor(Executors.newFixedThreadPool(4))
            .build(),
        WorkManagerTestInitHelper.ExecutorsMode.PRESERVE_EXECUTORS,
    )
    return WorkManager.getInstance(context)
}

/** Robolectric pauses the main looper, which WorkManager needs to start and finish workers. */
fun pumpMainLooperFor(millis: Long) {
    val end = System.currentTimeMillis() + millis
    do {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(5)
    } while (System.currentTimeMillis() < end)
}

fun WorkManager.pendingUniqueWork(name: String): WorkInfo =
    getWorkInfosForUniqueWork(name).get().single { !it.state.isFinished }

fun WorkManager.awaitFinished(id: UUID) {
    val deadline = System.currentTimeMillis() + 10_000
    while (getWorkInfoById(id).get()?.state?.isFinished == false) {
        check(System.currentTimeMillis() < deadline) { "Work $id did not finish" }
        pumpMainLooperFor(20)
    }
    pumpMainLooperFor(300)
}

fun Context.isNotificationShown(id: Int): Boolean {
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    return Shadows.shadowOf(manager).getNotification(id) != null
}

suspend fun NuanceDao.seedDueCards(count: Int, now: Instant = Instant.now()) {
    (1..count).forEach { i ->
        upsertCard(
            CardEntity(
                id = "c$i",
                term = "term-$i",
                ipa = "",
                partOfSpeech = "noun",
                register = "Trung tính",
                nuanceVi = "Nghĩa",
                exampleEn = "Example",
                exampleVi = "Ví dụ",
                clozePrompt = "Cloze",
                cueVi = "Gợi ý",
                createdAt = now.toString(),
                updatedAt = now.toString(),
            ),
        )
        upsertFsrsState(
            FsrsStateEntity(
                cardId = "c$i",
                dueAt = now.minus(Duration.ofHours(1)).toString(),
                reps = 3,
                state = FsrsScheduler.STATE_REVIEW,
                updatedAt = now.toString(),
            ),
        )
    }
}
