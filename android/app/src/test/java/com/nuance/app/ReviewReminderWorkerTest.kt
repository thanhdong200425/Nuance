package com.nuance.app

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.nuance.app.worker.ReminderScheduler
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = NuanceApplication::class)
class ReviewReminderWorkerTest {
    private val app: NuanceApplication = ApplicationProvider.getApplicationContext()
    private val originalTimeZone = TimeZone.getDefault()
    private val reminderTime get() = LocalTime.now().minusMinutes(5)
    private lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        // Pin local time to around noon so "five minutes ago" never crosses midnight.
        val utcHour = Instant.now().atZone(ZoneOffset.UTC).hour
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(12 - utcHour)))

        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        pumpMainLooperFor(1_000) // Let NuanceApplication.onCreate finish its own scheduling first.
        workManager = installThreadedTestWorkManager(app)
        runBlocking {
            app.container.database.clearAllTables()
            app.container.settingsStore.updateDailyCap(15)
            app.container.settingsStore.updateReminder(true, reminderTime.hour, reminderTime.minute)
            app.container.dao.seedDueCards(3)
        }
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun reminderIsDeliveredWhenItsOwnRunStartsTheProcess() {
        repeat(5) { round ->
            (app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
            scheduleReminder()
            val due = pendingReminder().id

            app.onCreate()
            // Throws when the run was already replaced; the assertion below reports that as a lost reminder.
            runCatching { WorkManagerTestInitHelper.getTestDriver(app)!!.setInitialDelayMet(due) }
            workManager.awaitFinished(due)

            assertTrue("Reminder lost in round $round", app.isNotificationShown(DAILY_NOTIFICATION_ID))
            assertEquals(WorkInfo.State.ENQUEUED, pendingReminder().state)
            assertNotEquals("Tomorrow's reminder must be scheduled", due, pendingReminder().id)
        }
    }

    @Test
    fun processStartKeepsPendingReminderWhileSettingsReplaceIt() {
        scheduleReminder()
        val pending = pendingReminder().id

        app.onCreate()
        pumpMainLooperFor(1_000)
        assertEquals(pending, pendingReminder().id)

        scheduleReminder()
        assertNotEquals(pending, pendingReminder().id)
    }

    private fun scheduleReminder() =
        ReminderScheduler.scheduleDaily(app, true, reminderTime.hour, reminderTime.minute)

    private fun pendingReminder(): WorkInfo =
        workManager.pendingUniqueWork(ReminderScheduler.WORK_DAILY_REMINDER)

    private companion object {
        const val DAILY_NOTIFICATION_ID = 2001
    }
}
