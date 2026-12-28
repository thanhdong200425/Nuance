package com.nuance.app

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.local.ReviewLogEntity
import com.nuance.app.worker.DueThresholdWorker
import com.nuance.app.worker.ReminderScheduler
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.Executors

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = NuanceApplication::class)
class DueThresholdWorkerTest {
    private val app: NuanceApplication = ApplicationProvider.getApplicationContext()
    private val dao get() = app.container.dao
    private val settingsStore get() = app.container.settingsStore
    private val originalTimeZone = TimeZone.getDefault()
    private lateinit var workManager: WorkManager
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        // Pin local time to around noon so quiet hours never depend on when the suite runs.
        val utcHour = Instant.now().atZone(ZoneOffset.UTC).hour
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(12 - utcHour)))

        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        pumpFor(1_000) // Let NuanceApplication.onCreate finish its own scheduling first.
        WorkManagerTestInitHelper.initializeTestWorkManager(
            app,
            Configuration.Builder()
                .setExecutor(Executors.newFixedThreadPool(4))
                .setTaskExecutor(Executors.newFixedThreadPool(4))
                .build(),
            WorkManagerTestInitHelper.ExecutorsMode.PRESERVE_EXECUTORS,
        )
        workManager = WorkManager.getInstance(app)
        server = MockWebServer().apply { start() }
        // The database and DataStores are process-wide singletons, so earlier tests leak into this one.
        runBlocking {
            app.container.database.clearAllTables()
            app.container.tokenStore.clearToken()
            settingsStore.updateDailyCap(15)
            settingsStore.updateApiBaseUrl(server.url("/").toString().trimEnd('/'))
            settingsStore.setLastDueAlertAt(null)
        }
    }

    @After
    fun tearDown() {
        server.close()
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun alertRespectsCooldownWhenWorkerSyncsFirst() {
        seedDueCards(6)
        runBlocking { app.container.tokenStore.saveToken("token") }
        repeat(2) {
            server.enqueue(
                MockResponse.Builder()
                    .body("""{"serverTime":"${Instant.now()}","cards":[],"fsrsStates":[],"reviewLogs":[]}""")
                    .build(),
            )
        }

        runPendingCheck()
        assertEquals(1, server.requestCount)
        assertTrue(isAlertShown())
        assertTrue("Cooldown must be recorded", runBlocking { settingsStore.getLastDueAlertAt() } != null)
        assertTrue("Next check should wait for the cooldown", minutesUntilNextCheck() > 200)

        notificationManager().cancelAll()
        runPendingCheck()
        assertEquals(2, server.requestCount)
        assertFalse("Cooldown must suppress a repeated alert", isAlertShown())
    }

    @Test
    fun noAlertWhenDailyCapIsAlreadyUsed() {
        runBlocking { settingsStore.updateDailyCap(5) }
        seedDueCards(20)
        val now = Instant.now()
        runBlocking {
            (1..5).forEach { i ->
                dao.insertReviewLog(
                    ReviewLogEntity(id = "log$i", cardId = "c$i", mode = "cloze", rating = 3, reviewedAt = now.toString()),
                )
            }
        }

        runPendingCheck()
        assertFalse(isAlertShown())
    }

    @Test
    fun processStartKeepsPendingCheckWhileDataChangesReplaceIt() {
        seedDueCards(6)
        ReminderScheduler.scheduleDueThresholdAt(app, true, Instant.now().plus(Duration.ofHours(1)))
        val pending = pendingCheck().id

        runBlocking { app.container.repository.refreshDueNotificationSchedule(replaceExisting = false) }
        assertEquals(pending, pendingCheck().id)

        runBlocking { app.container.repository.refreshDueNotificationSchedule() }
        assertNotEquals(pending, pendingCheck().id)
    }

    private fun seedDueCards(count: Int) = runBlocking {
        val now = Instant.now()
        (1..count).forEach { i ->
            dao.upsertCard(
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
            dao.upsertFsrsState(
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

    /** Runs the exact check now and waits until it has scheduled its successor. */
    private fun runPendingCheck() {
        ReminderScheduler.scheduleDueThresholdAt(app, true, Instant.now().plus(Duration.ofHours(1)))
        val id: UUID = pendingCheck().id
        WorkManagerTestInitHelper.getTestDriver(app)!!.setInitialDelayMet(id)
        val deadline = System.currentTimeMillis() + 10_000
        while (workManager.getWorkInfoById(id).get()?.state?.isFinished == false) {
            check(System.currentTimeMillis() < deadline) { "Due check did not finish" }
            pumpFor(20)
        }
        pumpFor(300)
    }

    private fun pendingCheck(): WorkInfo =
        workManager.getWorkInfosForUniqueWork(ReminderScheduler.WORK_DUE_THRESHOLD_EXACT).get()
            .single { !it.state.isFinished }

    private fun minutesUntilNextCheck(): Long =
        Duration.ofMillis(pendingCheck().nextScheduleTimeMillis - System.currentTimeMillis()).toMinutes()

    private fun notificationManager() =
        app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun isAlertShown(): Boolean =
        Shadows.shadowOf(notificationManager()).getNotification(DueThresholdWorker.NOTIFICATION_ID) != null

    private fun pumpFor(millis: Long) {
        val end = System.currentTimeMillis() + millis
        do {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        } while (System.currentTimeMillis() < end)
    }
}
