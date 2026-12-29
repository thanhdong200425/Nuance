package com.nuance.app

import android.app.Application
import com.nuance.app.data.audio.AudioPlayerManager
import com.nuance.app.data.local.NuanceDatabase
import com.nuance.app.data.local.SecureTokenStore
import com.nuance.app.data.local.SettingsStore
import com.nuance.app.data.remote.NuanceApiClient
import com.nuance.app.data.repository.NuanceRepository
import com.nuance.app.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: NuanceDatabase by lazy { NuanceDatabase.getInstance(application) }
    val dao by lazy { database.nuanceDao() }
    val apiClient: NuanceApiClient by lazy { NuanceApiClient() }
    val settingsStore: SettingsStore by lazy { SettingsStore(application) }
    val tokenStore: SecureTokenStore by lazy { SecureTokenStore(application) }
    val audioPlayer: AudioPlayerManager by lazy { AudioPlayerManager(application, apiClient) }
    val repository: NuanceRepository by lazy {
        NuanceRepository(
            context = application,
            dao = dao,
            apiClient = apiClient,
            settingsStore = settingsStore,
            tokenStore = tokenStore,
            audioPlayer = audioPlayer,
        )
    }
}

class NuanceApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            val s = container.settingsStore.current()
            ReminderScheduler.scheduleDaily(
                context = this@NuanceApplication,
                enabled = s.reminderEnabled,
                hour = s.reminderHour,
                minute = s.reminderMinute,
                replaceExisting = false,
            )
            ReminderScheduler.schedulePeriodicDueCheck(
                context = this@NuanceApplication,
                enabled = s.reminderEnabled,
            )
            container.repository.refreshDueNotificationSchedule(replaceExisting = false)
        }
    }
}
