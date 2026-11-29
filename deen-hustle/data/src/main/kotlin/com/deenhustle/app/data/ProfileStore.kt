package com.deenhustle.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.deenhustle.app.core.profiles.LastSeenNetwork
import com.deenhustle.app.core.profiles.ProfileSettings
import com.deenhustle.app.core.profiles.SoundProfile
import com.deenhustle.app.core.profiles.SsidHasher
import com.deenhustle.app.data.alarm.DirectBootStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Smart sound profiles (FR-09). Device-protected (adhans can fire before first unlock). Stores only
 * salted SSID hashes, never names. Nothing here leaves the device.
 */
@Singleton
class ProfileStore @Inject constructor(
    @DirectBootStorage private val dataStore: DataStore<Preferences>,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val settings: Flow<ProfileSettings> = dataStore.data.map { decode(it[KEY]) }

    suspend fun current(): ProfileSettings = settings.first()

    suspend fun update(transform: (ProfileSettings) -> ProfileSettings) {
        dataStore.edit { prefs ->
            val now = withSalt(decode(prefs[KEY]))
            prefs[KEY] = json.encodeToString(ProfileSettings.serializer(), transform(now))
        }
    }

    /** Tag the Wi-Fi the phone is on now (SSID read in the foreground) and remember this connection. */
    suspend fun tag(ssid: String, profile: SoundProfile, networkHandle: Long, nowMillis: Long) = update { s ->
        val hash = SsidHasher.hash(s.salt, ssid)
        val home = s.homeHashes - hash
        val work = s.workHashes - hash
        s.copy(
            homeHashes = if (profile == SoundProfile.HOME) home + hash else home,
            workHashes = if (profile == SoundProfile.WORK) work + hash else work,
            lastSeen = LastSeenNetwork(profile, networkHandle, nowMillis),
        )
    }

    /** Called on app resume with the current SSID: remembers which profile this connection is. */
    suspend fun observe(ssid: String?, networkHandle: Long?, nowMillis: Long) = update { s ->
        when {
            networkHandle == null -> s
            ssid == null -> s.copy(lastSeen = LastSeenNetwork(SoundProfile.UNKNOWN, networkHandle, nowMillis))
            else -> s.copy(lastSeen = LastSeenNetwork(s.profileForHash(SsidHasher.hash(s.salt, ssid)), networkHandle, nowMillis))
        }
    }

    suspend fun forgetNetworks() = update { it.copy(homeHashes = emptySet(), workHashes = emptySet(), lastSeen = null) }

    private fun withSalt(s: ProfileSettings) = if (s.salt.isNotEmpty()) s else s.copy(salt = newSalt())

    private fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    private fun decode(raw: String?): ProfileSettings = raw?.let {
        try {
            json.decodeFromString(ProfileSettings.serializer(), it)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    } ?: ProfileSettings()

    private companion object {
        val KEY = stringPreferencesKey("sound_profiles_json")
    }
}
