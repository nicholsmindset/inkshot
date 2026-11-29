package com.deenhustle.app.core

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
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
        /** Singapore reference point used by the parity test (FR-02). */
        val SINGAPORE = GeoPoint(1.3521, 103.8198)
    }
}

/**
 * Fallback calculator (FR-02), wrapping batoulapps adhan-kotlin (`adhan2`). Only used when the
 * MUIS table has no row for the date, or the user is outside Singapore. Every day it returns is
 * `source = CALCULATED` and must be labelled "Calculated" in the UI.
 *
 * Parameters: [CalculationMethod.SINGAPORE] — Fajr 20°, Isha 18°, Dhuhr +1 min, rounding up — and
 * Shafi'i Asr. adhan2 0.0.7 already applies the Dhuhr +1 min for this method, so no
 * extra methodAdjustments are added here.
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
        fun singaporeParameters(): CalculationParameters =
            CalculationMethod.SINGAPORE.parameters.copy(madhab = Madhab.SHAFI, rounding = Rounding.UP)
    }
}
