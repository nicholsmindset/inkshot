package com.deenhustle.app.core.track

import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.core.PrayerWindow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.minutes

/**
 * Parameters for the optional Sunnah reminders (FR-10). The authoritative copy, with its `source`,
 * is `content/sunnah_times.json`; a test keeps these defaults identical to it.
 * TODO(asatizah-review): confirm the Duha offsets and the night definition before launch.
 */
@Serializable
data class SunnahParameters(
    /** Duha starts this long after Syuruk (sun risen above the horizon). */
    val duhaStartAfterSunriseMinutes: Int = 20,
    /** Duha ends this long before Zohor. */
    val duhaEndBeforeDhuhrMinutes: Int = 10,
) {
    init {
        require(duhaStartAfterSunriseMinutes in 0..60)
        require(duhaEndBeforeDhuhrMinutes in 0..60)
    }
}

/** `content/sunnah_times.json`. */
@Serializable
data class SunnahContent(
    val source: String,
    val reviewedOn: String,
    /** "maghrib-to-fajr": the night is measured from Maghrib to the next Subuh. */
    val nightDefinition: String,
    val parameters: SunnahParameters,
) {
    companion object {
        fun parse(text: String): SunnahContent = Json { ignoreUnknownKeys = true }.decodeFromString<SunnahContent>(text).also {
            require(it.source.isNotBlank()) { "sunnah_times.json needs a source" }
            require(it.nightDefinition == "maghrib-to-fajr") { "Only maghrib-to-fajr is implemented" }
        }
    }
}

object SunnahTimes {
    /** Duha window on [day]: Syuruk + start offset → Zohor − end offset. Labelled with Dhuhr (the prayer it precedes). */
    fun duha(day: PrayerDay, p: SunnahParameters = SunnahParameters()): PrayerWindow = PrayerWindow(
        Prayer.DHUHR,
        day.instantOf(Prayer.SUNRISE) + p.duhaStartAfterSunriseMinutes.minutes,
        day.instantOf(Prayer.DHUHR) - p.duhaEndBeforeDhuhrMinutes.minutes,
    )

    /**
     * Last third of the night ending at [day]'s Subuh, with the night = [previousDay]'s Maghrib → [day]'s Subuh.
     * Labelled with Fajr (the prayer that ends it).
     */
    fun lastThirdOfNight(previousDay: PrayerDay, day: PrayerDay): PrayerWindow {
        val start = previousDay.instantOf(Prayer.MAGHRIB)
        val end = day.instantOf(Prayer.FAJR)
        return PrayerWindow(Prayer.FAJR, end - (end - start) / 3, end)
    }
}
