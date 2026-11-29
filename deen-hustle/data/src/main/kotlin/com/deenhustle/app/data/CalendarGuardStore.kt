package com.deenhustle.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.deenhustle.app.core.calendar.CalendarGuardSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Calendar guard settings (v2 Prompt 13). Credential storage: the calendar is only readable once unlocked anyway. */
@Singleton
class CalendarGuardStore @Inject constructor(private val dataStore: DataStore<Preferences>) {
    private val json = Json { ignoreUnknownKeys = true }

    val settings: Flow<CalendarGuardSettings> = dataStore.data.map { p ->
        p[KEY]?.let { runCatching { json.decodeFromString<CalendarGuardSettings>(it) }.getOrNull() } ?: CalendarGuardSettings()
    }

    suspend fun current(): CalendarGuardSettings = settings.first()

    suspend fun update(transform: (CalendarGuardSettings) -> CalendarGuardSettings) {
        dataStore.edit { p ->
            val old = p[KEY]?.let { runCatching { json.decodeFromString<CalendarGuardSettings>(it) }.getOrNull() } ?: CalendarGuardSettings()
            p[KEY] = json.encodeToString(transform(old))
        }
    }

    private companion object { val KEY = stringPreferencesKey("calendar_guard") }
}
