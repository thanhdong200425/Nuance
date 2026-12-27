package com.nuance.app.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nuance.app.BuildConfig
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nuance_settings",
)

@Immutable
data class AppSettings(
    val apiBaseUrl: String = BuildConfig.DEFAULT_API_BASE_URL,
    val preferredAccent: Accent = Accent.US,
    val dailyCap: Int = 15,
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 7,
    val reminderMinute: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastSyncAt: String? = null,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val PREFERRED_ACCENT = stringPreferencesKey("preferred_accent")
        val DAILY_CAP = intPreferencesKey("daily_cap")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_SYNC_AT = stringPreferencesKey("last_sync_at")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            apiBaseUrl = prefs[Keys.API_BASE_URL]?.takeIf { it.isNotBlank() }
                ?: BuildConfig.DEFAULT_API_BASE_URL,
            preferredAccent = prefs[Keys.PREFERRED_ACCENT]
                ?.let { raw -> runCatching { Accent.valueOf(raw) }.getOrNull() }
                ?: Accent.US,
            dailyCap = (prefs[Keys.DAILY_CAP] ?: 15).coerceIn(5, 30),
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: true,
            reminderHour = (prefs[Keys.REMINDER_HOUR] ?: 7).coerceIn(0, 23),
            reminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            lastSyncAt = prefs[Keys.LAST_SYNC_AT],
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun updateApiBaseUrl(url: String) {
        val normalized = url.trim().trimEnd('/').ifEmpty { BuildConfig.DEFAULT_API_BASE_URL }
        context.settingsDataStore.edit { it[Keys.API_BASE_URL] = normalized }
    }

    suspend fun updatePreferredAccent(accent: Accent) {
        context.settingsDataStore.edit { it[Keys.PREFERRED_ACCENT] = accent.name }
    }

    suspend fun updateDailyCap(cap: Int) {
        context.settingsDataStore.edit { it[Keys.DAILY_CAP] = cap.coerceIn(5, 30) }
    }

    suspend fun updateReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.settingsDataStore.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateLastSyncAt(timestamp: String) {
        context.settingsDataStore.edit { it[Keys.LAST_SYNC_AT] = timestamp }
    }
}
