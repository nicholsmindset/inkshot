package com.deenhustle.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.SingaporeArea
import com.deenhustle.app.data.alarm.DirectBootStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.IllegalTimeZoneException
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The location prayer times are computed for (FR-03 onboarding). Default: Singapore (MUIS).
 * Stored only on this device, in device-protected storage so alarms can be rescheduled before
 * first unlock. Coordinates never leave the device (CLAUDE.md #3).
 */
@Singleton
class LocationSettings @Inject constructor(
    @DirectBootStorage private val dataStore: DataStore<Preferences>,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val location: Flow<PrayerLocation> = dataStore.data.map { decode(it[KEY]) }

    suspend fun current(): PrayerLocation = location.first()

    suspend fun setSingapore() = save(Stored(singapore = true))

    /** From a one-time GPS fix. Inside Singapore → MUIS; elsewhere → calculated in [zone]. */
    suspend fun setFromFix(point: GeoPoint, zone: TimeZone): PrayerLocation {
        val location = if (SingaporeArea.contains(point)) PrayerLocation.Singapore else PrayerLocation.Elsewhere(point, zone)
        save(
            when (location) {
                PrayerLocation.Singapore -> Stored(singapore = true)
                is PrayerLocation.Elsewhere -> Stored(singapore = false, latitude = point.latitude, longitude = point.longitude, zone = zone.id)
            },
        )
        return location
    }

    private suspend fun save(stored: Stored) {
        dataStore.edit { it[KEY] = json.encodeToString(Stored.serializer(), stored) }
    }

    private fun decode(raw: String?): PrayerLocation {
        val s = raw?.let {
            try {
                json.decodeFromString(Stored.serializer(), it)
            } catch (_: SerializationException) {
                null
            }
        } ?: return PrayerLocation.Singapore
        if (s.singapore || s.latitude == null || s.longitude == null || s.zone == null) return PrayerLocation.Singapore
        return try {
            PrayerLocation.Elsewhere(GeoPoint(s.latitude, s.longitude), TimeZone.of(s.zone))
        } catch (_: IllegalTimeZoneException) {
            PrayerLocation.Singapore
        } catch (_: IllegalArgumentException) {
            PrayerLocation.Singapore
        }
    }

    @Serializable
    private data class Stored(
        val singapore: Boolean,
        val latitude: Double? = null,
        val longitude: Double? = null,
        val zone: String? = null,
    )

    private companion object {
        val KEY = stringPreferencesKey("prayer_location_json")
    }
}
