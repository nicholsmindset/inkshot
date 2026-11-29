package com.deenhustle.app.core

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.model.Rounding
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class PrayerTimesCalculatorTest {

    private val date = LocalDate(2026, 11, 29)

    @Test
    fun `singapore configuration is MUIS-like with precaution`() {
        val p = PrayerTimesCalculator.singaporeParameters()
        assertEquals(CalculationMethod.SINGAPORE, p.method)
        assertEquals(20.0, p.fajrAngle)
        assertEquals(18.0, p.ishaAngle)
        assertEquals(Madhab.SHAFI, p.madhab)
        assertEquals(Rounding.UP, p.rounding)
        assertEquals(1, p.methodAdjustments.dhuhr) // built into adhan2 for SINGAPORE
        assertEquals(PrayerTimesCalculator.PRECAUTION, p.prayerAdjustments)
    }

    @Test
    fun `calculated days are labelled CALCULATED and use the given zone`() {
        val day = PrayerTimesCalculator().calculate(date, GeoPoint.SINGAPORE)
        assertEquals(TimesSource.CALCULATED, day.source)
        assertEquals(SingaporeTimeZone, day.timeZone)
        assertEquals(date, day.date)
    }

    @Test
    fun `precaution moves start times later and Syuruk earlier`() {
        val raw = PrayerTimesCalculator(PrayerTimesCalculator.rawSingaporeParameters()).calculate(date, GeoPoint.SINGAPORE)
        val safe = PrayerTimesCalculator().calculate(date, GeoPoint.SINGAPORE)
        for (p in Prayer.entries) {
            val expected = when (p) {
                Prayer.SUNRISE -> -1L
                Prayer.ASR, Prayer.MAGHRIB -> 2L
                else -> 1L
            }
            assertEquals(expected, (safe.instantOf(p) - raw.instantOf(p)).inWholeMinutes, p.name)
        }
    }

    @Test
    fun `other locations are calculated in their own zone`() {
        val kl = PrayerTimesCalculator().calculate(date, GeoPoint(3.139, 101.6869), TimeZone.of("Asia/Kuala_Lumpur"))
        val sg = PrayerTimesCalculator().calculate(date, GeoPoint.SINGAPORE)
        assertEquals(TimeZone.of("Asia/Kuala_Lumpur"), kl.timeZone)
        assertNotEquals(sg.instantOf(Prayer.MAGHRIB), kl.instantOf(Prayer.MAGHRIB)) // KL is ~10 min later
    }
}
