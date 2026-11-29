package com.deenhustle.app.core.alarm

import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import com.deenhustle.app.core.ramadan.RamadanSettings
import kotlinx.serialization.Serializable

/** How a prayer alerts (FR-05). Tap on Today cycles SOUND → VIBRATE → SILENT. */
@Serializable
enum class AlertMode { SOUND, VIBRATE, SILENT }

/** Per-prayer alarm settings. Only fard prayers alarm; Syuruk is never an adhan. */
@Serializable
data class PrayerAlarm(
    val enabled: Boolean = true,
    val mode: AlertMode = AlertMode.SOUND,
    /** Minutes after the adhan for the iqamah reminder, or null for none (FR-06). */
    val iqamahOffsetMinutes: Int? = null,
) {
    init {
        iqamahOffsetMinutes?.let { require(it in IQAMAH_RANGE) { "iqamah offset must be in $IQAMAH_RANGE, was $it" } }
    }

    companion object {
        val IQAMAH_RANGE = 1..60
    }
}

/** All alarm settings, persisted as JSON in device-protected DataStore so they work before first unlock. */
@Serializable
data class AlarmSettings(
    val prayers: Map<Prayer, PrayerAlarm> = Prayer.entries.filter { it.isFard }.associateWith { PrayerAlarm() },
    /** Adhan sound for Dhuhr, Asr, Maghrib, Isha. Ids are defined by the :alarms sound catalogue. */
    val adhanSoundId: String = DEFAULT_SOUND_ID,
    /** Fajr traditionally has its own adhan. */
    val fajrAdhanSoundId: String = DEFAULT_FAJR_SOUND_ID,
    /** Pre-prayer reminder, minutes before each enabled adhan, or null for none (FR-06). */
    val reminderMinutesBefore: Int? = null,
    /** Optional Sunnah reminders (FR-10), off by default. */
    val duhaReminder: Boolean = false,
    val tahajjudReminder: Boolean = false,
    /** Fajr Rise alarm clock (FR-08), off by default. */
    val fajrRise: FajrRiseSettings = FajrRiseSettings(),
    /** Ramadan mode (v2 Prompt 11): calendar override and the Tarawih reminder. */
    val ramadan: RamadanSettings = RamadanSettings(),
) {
    init {
        reminderMinutesBefore?.let { require(it in REMINDER_RANGE) { "reminder must be in $REMINDER_RANGE, was $it" } }
        require(prayers.keys.all { it.isFard }) { "Only fard prayers can alarm: ${prayers.keys}" }
    }

    operator fun get(prayer: Prayer): PrayerAlarm = prayers[prayer] ?: DISABLED

    fun soundIdFor(prayer: Prayer): String = if (prayer == Prayer.FAJR) fajrAdhanSoundId else adhanSoundId

    fun with(prayer: Prayer, alarm: PrayerAlarm): AlarmSettings {
        require(prayer.isFard) { "$prayer cannot alarm" }
        return copy(prayers = prayers + (prayer to alarm))
    }

    companion object {
        val REMINDER_RANGE = 5..30
        const val DEFAULT_SOUND_ID = "placeholder_a"
        const val DEFAULT_FAJR_SOUND_ID = "placeholder_b"
        private val DISABLED = PrayerAlarm(enabled = false)
    }
}
