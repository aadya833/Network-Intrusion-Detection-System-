package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AlertSeverity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sentinelDataStore: DataStore<Preferences> by preferencesDataStore(name = "sentinel_settings")

data class MonitorSettings(
    val monitoringEnabled: Boolean = true,
    val pollIntervalSeconds: Int = 1,
    val vibrationEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val minNotificationSeverity: AlertSeverity = AlertSeverity.MEDIUM
)

class SentinelPreferences(private val context: Context) {
    private object Keys {
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val POLL_INTERVAL_SEC = intPreferencesKey("poll_interval_sec")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val MIN_NOTIF_SEVERITY = stringPreferencesKey("min_notif_severity")
    }

    val settings: Flow<MonitorSettings> = context.sentinelDataStore.data.map { prefs ->
        MonitorSettings(
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
            pollIntervalSeconds = (prefs[Keys.POLL_INTERVAL_SEC] ?: 1).coerceIn(1, 5),
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            minNotificationSeverity = AlertSeverity.fromString(prefs[Keys.MIN_NOTIF_SEVERITY] ?: AlertSeverity.MEDIUM.name)
        )
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setPollIntervalSeconds(seconds: Int) {
        context.sentinelDataStore.edit { it[Keys.POLL_INTERVAL_SEC] = seconds.coerceIn(1, 5) }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setMinNotificationSeverity(severity: AlertSeverity) {
        context.sentinelDataStore.edit { it[Keys.MIN_NOTIF_SEVERITY] = severity.name }
    }
}
