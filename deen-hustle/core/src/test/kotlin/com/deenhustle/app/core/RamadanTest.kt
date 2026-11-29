package com.deenhustle.app.core

import com.deenhustle.app.core.ramadan.AnnouncedRamadan
import com.deenhustle.app.core.ramadan.RamadanCalendar
import com.deenhustle.app.core.ramadan.RamadanClock
import com.deenhustle.app.core.ramadan.RamadanContent
import com.deenhustle.app.core.ramadan.RamadanDates
import com.deenhustle.app.core.ramadan.RamadanMode
import com.deenhustle.app.core.ramadan.RamadanSettings
import com.deenhustle.app.core.ramadan.RamadanSource
import com.deenhustle.app.core.ramadan.RamadanTarget
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File

class RamadanTest {
    private val content = RamadanContent.DEFAULT
    private val none = RamadanSettings()

    @Test
    fun `umm al-qura is the default`() {
        // Umm al-Qura: 1 Ramadan 1447 = 18 Feb 2026, 1 Syawal = 20 Mar 2026 (30 days).
        assertEquals(com.deenhustle.app.core.ramadan.RamadanDay(1447, 1, RamadanSource.UMM_AL_QURA), RamadanCalendar.dayOf(LocalDate(2026, 2, 18), none, content))
        assertEquals(30, RamadanCalendar.dayOf(LocalDate(2026, 3, 19), none, content)!!.dayNumber)
        assertNull(RamadanCalendar.dayOf(LocalDate(2026, 3, 20), none, content))
        assertNull(RamadanCalendar.dayOf(LocalDate(2026, 2, 17), none, content))
    }

    @Test
    fun `the user's dates override umm al-qura, including outside their range`() {
        // e.g. the local announcement started a day later and ran 29 days
        val user = none.copy(userDates = RamadanDates(1447, LocalDate(2026, 2, 19), 29))
        assertNull(RamadanCalendar.dayOf(LocalDate(2026, 2, 18), user, content)) // UQ says day 1, override says not yet
        assertEquals(com.deenhustle.app.core.ramadan.RamadanDay(1447, 1, RamadanSource.USER), RamadanCalendar.dayOf(LocalDate(2026, 2, 19), user, content))
        assertEquals(29, RamadanCalendar.dayOf(LocalDate(2026, 3, 19), user, content)!!.dayNumber)
        assertNull(RamadanCalendar.dayOf(LocalDate(2026, 3, 20), user, content))
    }

    @Test
    fun `muis-announced dates from content beat umm al-qura, the user beats both`() {
        val announced = content.copy(announced = listOf(AnnouncedRamadan(RamadanDates(1447, LocalDate(2026, 2, 19), 30), source = "test announcement")))
        assertEquals(RamadanSource.MUIS_ANNOUNCED, RamadanCalendar.dayOf(LocalDate(2026, 2, 20), none, announced)!!.source)
        val user = none.copy(userDates = RamadanDates(1447, LocalDate(2026, 2, 20), 29))
        assertEquals(RamadanSource.USER, RamadanCalendar.dayOf(LocalDate(2026, 2, 21), user, announced)!!.source)
    }

    @Test
    fun `modes force the ui on or off`() {
        val notRamadan = LocalDate(2026, 11, 29)
        assertFalse(RamadanCalendar.active(notRamadan, none, content))
        assertTrue(RamadanCalendar.active(notRamadan, none.copy(mode = RamadanMode.ON), content))
        assertFalse(RamadanCalendar.active(LocalDate(2026, 3, 1), none.copy(mode = RamadanMode.OFF), content))
    }

    @Test
    fun `current or next ramadan follows the override`() {
        assertEquals(RamadanDates(1447, LocalDate(2026, 2, 18), 30) to RamadanSource.UMM_AL_QURA, RamadanCalendar.currentOrNext(LocalDate(2026, 3, 1), none, content))
        assertEquals(RamadanDates(1447, LocalDate(2026, 2, 18), 30) to RamadanSource.UMM_AL_QURA, RamadanCalendar.currentOrNext(LocalDate(2026, 1, 5), none, content))
        val user = none.copy(userDates = RamadanDates(1447, LocalDate(2026, 2, 19), 29))
        assertEquals(RamadanDates(1447, LocalDate(2026, 2, 19), 29) to RamadanSource.USER, RamadanCalendar.currentOrNext(LocalDate(2026, 3, 1), user, content))
        // After Ramadan 1447, the next one (1448, Umm al-Qura) is found.
        assertEquals(1448, RamadanCalendar.currentOrNext(LocalDate(2026, 11, 29), none, content)!!.first.hijriYear)
    }

    @Test
    fun `ramadan has 29 or 30 days`() {
        assertThrows<IllegalArgumentException> { RamadanDates(1447, LocalDate(2026, 2, 18), 28) }
        assertThrows<IllegalArgumentException> { RamadanDates(1447, LocalDate(2026, 2, 18), 31) }
    }

    @Test
    fun `umm al-qura start helper finds the next first of ramadan`() {
        assertEquals(LocalDate(2026, 2, 18), RamadanCalendar.ummAlQuraStart(LocalDate(2026, 1, 1)))
    }

    @Test
    fun `imsak is subuh minus the offset and the countdown targets imsak then iftar`() {
        val table = MuisTimetable.parse(File(System.getProperty("muis.assets.dir"), "2026.json").readText(), 2026)
        val d = table[LocalDate(2026, 3, 1)]!!
        val n = table[LocalDate(2026, 3, 2)]!!
        fun at(h: Int, m: Int, day: Int = 1) = LocalDateTime(2026, 3, day, h, m).toInstant(SingaporeTimeZone)
        val times = RamadanClock.times(d, content)
        assertEquals(d.instantOf(Prayer.FAJR) - kotlin.time.Duration.parse("10m"), times.imsak)
        assertEquals(d.instantOf(Prayer.MAGHRIB), times.iftar)
        assertEquals(RamadanTarget.IMSAK, RamadanClock.next(at(3, 0), d, n, content).first)
        assertEquals(RamadanTarget.IFTAR to times.iftar, RamadanClock.next(at(12, 0), d, n, content))
        assertEquals(RamadanTarget.IMSAK to RamadanClock.times(n, content).imsak, RamadanClock.next(at(21, 0), d, n, content))
    }

    @Test
    fun `content file parses, has a source and never invents announced dates`() {
        val c = RamadanContent.parse(File("../content/ramadan.json").readText())
        assertEquals(10, c.imsakMinutesBeforeSubuh)
        assertTrue(c.source.contains("asatizah-review"))
        assertTrue(c.announced.all { it.source.isNotBlank() })
    }
}
