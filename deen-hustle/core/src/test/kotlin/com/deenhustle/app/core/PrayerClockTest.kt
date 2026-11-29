package com.deenhustle.app.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class PrayerClockTest {

    private val table by lazy {
        MuisTimetable.parse(File(System.getProperty("muis.assets.dir"), "2026.json").readText(), expectedYear = 2026)
    }
    private val y = table[LocalDate(2026, 11, 28)]!!
    private val t = table[LocalDate(2026, 11, 29)]!! // 05:30 06:52 12:55 16:18 18:55 20:09
    private val n = table[LocalDate(2026, 11, 30)]!! // Subuh 05:30

    private fun at(h: Int, m: Int, d: Int = 29) = LocalDateTime(2026, 11, d, h, m).toInstant(SingaporeTimeZone)

    @Test
    fun `during Asar the window ends at Maghrib and the next prayer is Maghrib`() {
        val m = PrayerClock.moment(at(17, 43), y, t, n)
        assertEquals(Prayer.ASR, m.current!!.prayer)
        assertEquals(1.hours + 12.minutes, m.untilCurrentEnds) // "Asar ends in 1h 12m"
        assertEquals(Prayer.MAGHRIB, m.nextPrayer)
        assertEquals(at(18, 55), m.nextAt)
    }

    @Test
    fun `between Syuruk and Zohor there is no current window`() {
        val m = PrayerClock.moment(at(9, 0), y, t, n)
        assertNull(m.current)
        assertEquals(Prayer.DHUHR, m.nextPrayer)
    }

    @Test
    fun `Subuh window ends at Syuruk`() {
        val m = PrayerClock.moment(at(6, 0), y, t, n)
        assertEquals(Prayer.FAJR, m.current!!.prayer)
        assertEquals(at(6, 52), m.current!!.end)
        assertEquals(Prayer.DHUHR, m.nextPrayer) // Syuruk is not a prayer
    }

    @Test
    fun `after midnight we are still in last night's Isyak`() {
        val m = PrayerClock.moment(at(2, 0), y, t, n)
        assertEquals(Prayer.ISHA, m.current!!.prayer)
        assertEquals(y.instantOf(Prayer.ISHA), m.current!!.start)
        assertEquals(Prayer.FAJR, m.nextPrayer)
        assertEquals(at(5, 30), m.nextAt)
    }

    @Test
    fun `after Isyak the next prayer is tomorrow's Subuh`() {
        val m = PrayerClock.moment(at(21, 0), y, t, n)
        assertEquals(Prayer.ISHA, m.current!!.prayer)
        assertEquals(at(5, 30, d = 30), m.nextAt)
    }

    @Test
    fun `at the exact prayer minute the new window has started`() {
        val m = PrayerClock.moment(at(16, 18), y, t, n)
        assertEquals(Prayer.ASR, m.current!!.prayer)
        assertEquals(0f, m.current!!.progress(at(16, 18)))
    }

    @Test
    fun `progress is the fraction of the window elapsed`() {
        val w = PrayerClock.moment(at(17, 0), y, t, n).current!!
        assertEquals(42f / 157f, w.progress(at(17, 0)), 0.0001f) // 16:18 → 18:55 is 157 min
    }

    @Test
    fun `loggable prayer after midnight is yesterday's isyak`() {
        val (prayer, date) = PrayerClock.loggableNow(PrayerClock.moment(at(1, 0), y, t, n), SingaporeTimeZone)!!
        assertEquals(Prayer.ISHA, prayer)
        assertEquals(LocalDate(2026, 11, 28), date)
        assertEquals(Prayer.ASR to LocalDate(2026, 11, 29), PrayerClock.loggableNow(PrayerClock.moment(at(17, 0), y, t, n), SingaporeTimeZone))
        assertNull(PrayerClock.loggableNow(PrayerClock.moment(at(9, 0), y, t, n), SingaporeTimeZone))
    }

    @Test
    fun `next boundary includes Syuruk`() {
        assertEquals(at(6, 52), PrayerClock.nextBoundary(at(6, 0), t, n))
    }

    @Test
    fun `names follow the chosen style`() {
        assertEquals("Isyak", Prayer.ISHA.displayName(NameStyle.MALAY))
        assertEquals("Isha", Prayer.ISHA.displayName(NameStyle.ENGLISH))
    }

    @Test
    fun `hijri dates follow Umm al-Qura`() {
        assertEquals(HijriDate(1447, 9, 1), HijriCalendar.from(LocalDate(2026, 2, 18))) // 1 Ramadan 1447
        assertEquals(HijriDate(1447, 10, 1), HijriCalendar.from(LocalDate(2026, 3, 20))) // 1 Syawal 1447
        assertEquals("1 Ramadan 1447 AH", HijriCalendar.from(LocalDate(2026, 2, 18)).format(NameStyle.ENGLISH))
        assertEquals("1 Syawal 1447 H", HijriCalendar.from(LocalDate(2026, 3, 20)).format(NameStyle.MALAY))
    }
}
