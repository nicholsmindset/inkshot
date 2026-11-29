package com.deenhustle.app.data.alarm

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.deenhustle.app.core.alarm.AlarmSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Alarm settings (FR-05/06), stored as JSON in a DataStore that lives in DEVICE-PROTECTED storage
 * so LOCKED_BOOT_COMPLETED can reschedule before the user unlocks.
 */
@Singleton
class AlarmSettingsStore @Inject constructor(
    @DirectBootStorage private val dataStore: DataStore<Preferences>,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val settings: Flow<AlarmSettings> = dataStore.data.map { prefs -> decode(prefs[KEY]) }

    suspend fun current(): AlarmSettings = settings.first()

    suspend fun update(transform: (AlarmSettings) -> AlarmSettings) {
        dataStore.edit { prefs -> prefs[KEY] = json.encodeToString(AlarmSettings.serializer(), transform(decode(prefs[KEY]))) }
    }

    /** A corrupt or out-of-range value falls back to defaults: alarms must keep working. */
    private fun decode(raw: String?): AlarmSettings = raw?.let {
        try {
            json.decodeFromString(AlarmSettings.serializer(), it)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    } ?: AlarmSettings()

    private companion object {
        val KEY = stringPreferencesKey("alarm_settings_json")
    }
}
