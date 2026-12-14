package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.MonitoringSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "kris_cam_prefs")

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
    val PIN_HASH = stringPreferencesKey("pin_hash")
    val PIN_SALT = stringPreferencesKey("pin_salt")
    val LOCK_TIMEOUT_SEC = intPreferencesKey("lock_timeout_sec")
    val STRICT_TLS = booleanPreferencesKey("strict_tls")
    val DISCONNECT_NOTIFS = booleanPreferencesKey("disconnect_notifs")
    val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
    val MAX_RECONNECT = intPreferencesKey("max_reconnect")
    val PREFER_SUB_GRID = booleanPreferencesKey("prefer_sub_grid")
    val METATRON_INTENSITY = floatPreferencesKey("metatron_intensity")
    val SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
    val SCHEDULE_START_H = intPreferencesKey("schedule_start_h")
    val SCHEDULE_START_M = intPreferencesKey("schedule_start_m")
    val SCHEDULE_END_H = intPreferencesKey("schedule_end_h")
    val SCHEDULE_END_M = intPreferencesKey("schedule_end_m")
    val SCHEDULE_DAYS = stringPreferencesKey("schedule_days")
  }

  val settingsFlow: Flow<AppSettings> = context.appDataStore.data.map { prefs ->
    val daysStr = prefs[Keys.SCHEDULE_DAYS] ?: "1,2,3,4,5,6,7"
    val days = daysStr.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet().ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
    AppSettings(
      biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
      pinHash = prefs[Keys.PIN_HASH] ?: "",
      pinSalt = prefs[Keys.PIN_SALT] ?: "",
      lockTimeoutSeconds = prefs[Keys.LOCK_TIMEOUT_SEC] ?: 60,
      strictTlsVerification = prefs[Keys.STRICT_TLS] ?: true,
      disconnectNotificationsEnabled = prefs[Keys.DISCONNECT_NOTIFS] ?: true,
      autoReconnectEnabled = prefs[Keys.AUTO_RECONNECT] ?: true,
      maxReconnectAttempts = prefs[Keys.MAX_RECONNECT] ?: 5,
      preferSubStreamInGrid = prefs[Keys.PREFER_SUB_GRID] ?: true,
      metatronGeometryIntensity = prefs[Keys.METATRON_INTENSITY] ?: 0.75f,
      schedule = MonitoringSchedule(
        enabled = prefs[Keys.SCHEDULE_ENABLED] ?: false,
        startHour = prefs[Keys.SCHEDULE_START_H] ?: 22,
        startMinute = prefs[Keys.SCHEDULE_START_M] ?: 0,
        endHour = prefs[Keys.SCHEDULE_END_H] ?: 6,
        endMinute = prefs[Keys.SCHEDULE_END_M] ?: 0,
        activeDays = days
      )
    )
  }

  suspend fun setBiometricEnabled(enabled: Boolean) {
    context.appDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
  }

  suspend fun setPinCredentials(hashBase64: String, saltBase64: String) {
    context.appDataStore.edit {
      it[Keys.PIN_HASH] = hashBase64
      it[Keys.PIN_SALT] = saltBase64
    }
  }

  suspend fun clearPinCredentials() {
    context.appDataStore.edit {
      it.remove(Keys.PIN_HASH)
      it.remove(Keys.PIN_SALT)
    }
  }

  suspend fun setLockTimeoutSeconds(seconds: Int) {
    context.appDataStore.edit { it[Keys.LOCK_TIMEOUT_SEC] = seconds }
  }

  suspend fun setStrictTls(strict: Boolean) {
    context.appDataStore.edit { it[Keys.STRICT_TLS] = strict }
  }

  suspend fun setDisconnectNotifications(enabled: Boolean) {
    context.appDataStore.edit { it[Keys.DISCONNECT_NOTIFS] = enabled }
  }

  suspend fun setAutoReconnect(enabled: Boolean, maxAttempts: Int) {
    context.appDataStore.edit {
      it[Keys.AUTO_RECONNECT] = enabled
      it[Keys.MAX_RECONNECT] = maxAttempts.coerceIn(1, 20)
    }
  }

  suspend fun setPreferSubStreamInGrid(preferSub: Boolean) {
    context.appDataStore.edit { it[Keys.PREFER_SUB_GRID] = preferSub }
  }

  suspend fun setMetatronIntensity(intensity: Float) {
    context.appDataStore.edit { it[Keys.METATRON_INTENSITY] = intensity.coerceIn(0f, 1f) }
  }

  suspend fun updateSchedule(schedule: MonitoringSchedule) {
    context.appDataStore.edit {
      it[Keys.SCHEDULE_ENABLED] = schedule.enabled
      it[Keys.SCHEDULE_START_H] = schedule.startHour
      it[Keys.SCHEDULE_START_M] = schedule.startMinute
      it[Keys.SCHEDULE_END_H] = schedule.endHour
      it[Keys.SCHEDULE_END_M] = schedule.endMinute
      it[Keys.SCHEDULE_DAYS] = schedule.activeDays.sorted().joinToString(",")
    }
  }
}
