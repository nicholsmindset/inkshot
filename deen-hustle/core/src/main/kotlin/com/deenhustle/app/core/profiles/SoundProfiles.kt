package com.deenhustle.app.core.profiles

import com.deenhustle.app.core.alarm.AlertMode
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import java.security.MessageDigest

/** Smart sound profiles (FR-09). */
@Serializable
enum class SoundProfile { HOME, WORK, UNKNOWN }

/** The Wi-Fi connection last seen while the app was open, and its profile. */
@Serializable
data class LastSeenNetwork(
    val profile: SoundProfile,
    /** `Network.getNetworkHandle()` — identifies this connection without any location permission. */
    val networkHandle: Long,
    val seenAtMillis: Long,
)

/** Optional backup when Wi-Fi can't be identified: Work during these hours. */
@Serializable
data class WorkSchedule(
    val enabled: Boolean = false,
    val days: Set<DayOfWeek> = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 18 * 60,
) {
    init {
        require(startMinute in 0 until 24 * 60 && endMinute in 1..24 * 60 && startMinute < endMinute) { "bad work hours" }
    }

    fun contains(t: LocalDateTime): Boolean {
        val m = t.hour * 60 + t.minute
        return t.dayOfWeek in days && m >= startMinute && m < endMinute
    }

    val start: LocalTime get() = LocalTime(startMinute / 60, startMinute % 60)
    val end: LocalTime get() = if (endMinute == 24 * 60) LocalTime(23, 59) else LocalTime(endMinute / 60, endMinute % 60)
}

/**
 * Stored on the device only (CLAUDE.md #3). SSIDs are never stored in plain text: only
 * SHA-256(salt ‖ ssid) with a random per-install [salt].
 */
@Serializable
data class ProfileSettings(
    val enabled: Boolean = false,
    val salt: String = "",
    val homeHashes: Set<String> = emptySet(),
    val workHashes: Set<String> = emptySet(),
    val lastSeen: LastSeenNetwork? = null,
    val schedule: WorkSchedule = WorkSchedule(),
) {
    fun profileForHash(hash: String): SoundProfile = when (hash) {
        in homeHashes -> SoundProfile.HOME
        in workHashes -> SoundProfile.WORK
        else -> SoundProfile.UNKNOWN
    }
}

object SsidHasher {
    /** Android reports SSIDs wrapped in quotes; "<unknown ssid>" means it was redacted. */
    fun normalise(raw: String?): String? {
        val s = raw?.trim()?.removeSurrounding("\"") ?: return null
        return s.takeIf { it.isNotEmpty() && it != "<unknown ssid>" }
    }

    fun hash(salt: String, ssid: String): String {
        require(salt.isNotEmpty()) { "salt required" }
        return MessageDigest.getInstance("SHA-256").digest((salt + "\u0000" + ssid).toByteArray()).joinToString("") { "%02x".format(it) }
    }
}

/** How the adhan actually plays once a profile is applied. */
data class Playback(val mode: AlertMode, val shortChime: Boolean)

object ProfileResolver {
    /**
     * [activeWifiHandle]: the handle of the current Wi-Fi connection, or null when not on Wi-Fi.
     * Same connection as last seen → its profile; else work-hours schedule → WORK; else UNKNOWN.
     */
    fun resolve(settings: ProfileSettings, activeWifiHandle: Long?, now: LocalDateTime): SoundProfile {
        if (!settings.enabled) return SoundProfile.UNKNOWN
        val last = settings.lastSeen
        if (activeWifiHandle != null && last != null && last.networkHandle == activeWifiHandle && last.profile != SoundProfile.UNKNOWN) {
            return last.profile
        }
        return if (settings.schedule.enabled && settings.schedule.contains(now)) SoundProfile.WORK else SoundProfile.UNKNOWN
    }

    /** Home = full adhan; Work = vibrate + short chime; Unknown = the user's per-prayer mode. SILENT is always respected. */
    fun apply(profile: SoundProfile, userMode: AlertMode): Playback = when {
        userMode == AlertMode.SILENT -> Playback(AlertMode.SILENT, shortChime = false)
        profile == SoundProfile.HOME -> Playback(AlertMode.SOUND, shortChime = false)
        profile == SoundProfile.WORK -> Playback(AlertMode.VIBRATE, shortChime = true)
        else -> Playback(userMode, shortChime = false)
    }
}
