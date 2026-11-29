package com.deenhustle.app.core

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerAdjustments
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import com.batoulapps.adhan2.model.Rounding
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** A point on Earth. */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude in -90.0..90.0) { "latitude out of range: $latitude" }
        require(longitude in -180.0..180.0) { "longitude out of range: $longitude" }
    }

    companion object {
        /** Singapore reference point (parity/safety tests and the SG fallback). */
        val SINGAPORE = GeoPoint(1.3521, 103.8198)
    }
}

/**
 * Fallback calculator (FR-02), wrapping batoulapps adhan-kotlin (`adhan2`). Only used when the
 * MUIS table has no row for the date, or the user is outside Singapore. Every day it returns is
 * `source = CALCULATED` and must be labelled "Calculated" in the UI.
 *
 * Model: [CalculationMethod.SINGAPORE] — Fajr 20°, Isha 18°, Dhuhr +1 min, rounding up — and
 * Shafi'i Asr. adhan2 0.0.7 already applies the Dhuhr +1 min for this method.
 *
 * The raw model is within ±1 min of MUIS (Asar up to +2) but not exact, and is sometimes EARLIER
 * than MUIS. So by default the calculator adds a precaution margin ([PRECAUTION]) so that a
 * calculated start time is never earlier than MUIS and Syuruk is never later — guarded in CI by
 * MuisSafetyTest. Exact parity of the raw model is tracked by MuisParityTest.
 */
class PrayerTimesCalculator(
    private val parameters: CalculationParameters = singaporeParameters(),
) {
    fun calculate(date: LocalDate, location: GeoPoint, timeZone: TimeZone = SingaporeTimeZone): PrayerDay {
        val times = PrayerTimes(
            coordinates = Coordinates(location.latitude, location.longitude),
            dateComponents = DateComponents(date.year, date.month.ordinal + 1, date.day),
            calculationParameters = parameters,
        )
        fun local(instant: Instant) = instant.toLocalDateTime(timeZone)
        return PrayerDay(
            date = date,
            subuh = local(times.fajr),
            syuruk = local(times.sunrise),
            zohor = local(times.dhuhr),
            asar = local(times.asr),
            maghrib = local(times.maghrib),
            isyak = local(times.isha),
            source = TimesSource.CALCULATED,
            timeZone = timeZone,
        )
    }

    companion object {
        /**
         * Precaution (ihtiyat) for calculated times only — never applied to MUIS times.
         * Start times are moved later so they are never earlier than MUIS; Syuruk (end of the Subuh
         * window) is moved earlier so it is never later. Maghrib and Asar need +2: with +1, MUIS 2025
         * was still later on 11 Ramadan days (Maghrib) and 17–18 Sep (Asar). Verified never-early on
         * every day of MUIS 2024–2026 by MuisSafetyTest (owner decision 2026-11-29).
         * TODO(asatizah-review): confirm these margins before launch.
         */
        val PRECAUTION = PrayerAdjustments(fajr = 1, sunrise = -1, dhuhr = 1, asr = 2, maghrib = 2, isha = 1)

        /** The raw model, without precaution. Used to measure parity with MUIS. */
        fun rawSingaporeParameters(): CalculationParameters =
            CalculationMethod.SINGAPORE.parameters.copy(madhab = Madhab.SHAFI, rounding = Rounding.UP)

        /** What the app uses: the raw model plus [PRECAUTION]. */
        fun singaporeParameters(): CalculationParameters = rawSingaporeParameters().copy(prayerAdjustments = PRECAUTION)
    }
}
