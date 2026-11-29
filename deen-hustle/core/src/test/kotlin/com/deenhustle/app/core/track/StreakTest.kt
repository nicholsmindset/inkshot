package com.deenhustle.app.core.track

import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.core.alarm.AlarmPlanner
import com.deenhustle.app.core.alarm.AlarmSettings
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File
import kotlin.time.Instant

class StreakTest {

    private val t0 = Instant.parse("2026-11-01T00:00:00Z")
    private val fard = Prayer.entries.filter { it.isFard }

    private fun day(date: LocalDate, status: PrayerStatus = PrayerStatus.ON_TIME, except: Map<Prayer, PrayerStatus?> = emptyMap()) =
        fard.mapNotNull { p ->
            val s = if (p in except) except[p] else status
            s?.let { PrayerLog(date, p, it, t0) }
        }

    private fun days(from: LocalDate, n: Int) = (0 until n).map { from.plus(DatePeriod(days = it)) }

    private val nov1 = LocalDate(2026, 11, 1)

    @Nested
    inner class DayCounts {
        @Test fun `all five on time counts`() = assertTrue(StreakCalculator.dayCounts(day(nov1)))

        @Test fun `any status except missed counts, including qada and mosque`() {
            assertTrue(StreakCalculator.dayCounts(day(nov1, except = mapOf(Prayer.FAJR to PrayerStatus.QADA, Prayer.DHUHR to PrayerStatus.MOSQUE, Prayer.ASR to PrayerStatus.LATE))))
        }

        @Test fun `a missed prayer does not count`() = assertFalse(StreakCalculator.dayCounts(day(nov1, except = mapOf(Prayer.ISHA to PrayerStatus.MISSED))))

        @Test fun `an unlogged prayer does not count`() = assertFalse(StreakCalculator.dayCounts(day(nov1, except = mapOf(Prayer.ASR to null))))

        @Test fun `syuruk is never tracked`() {
            assertThrows<IllegalArgumentException> { PrayerLog(nov1, Prayer.SUNRISE, PrayerStatus.ON_TIME, t0) }
        }
    }

    @Test
    fun `no logs means no streak and grace available`() {
        assertEquals(StreakSummary(0, 0, null, true), StreakCalculator.summarise(emptyList(), nov1))
    }

    @Test
    fun `consecutive complete days build the streak`() {
        val logs = days(nov1, 5).flatMap { day(it) }
        val s = StreakCalculator.summarise(logs, LocalDate(2026, 11, 5))
        assertEquals(5, s.current)
        assertEquals(5, s.best)
    }

    @Test
    fun `incomplete today does not break the streak`() {
        val logs = days(nov1, 4).flatMap { day(it) } + day(LocalDate(2026, 11, 5), except = mapOf(Prayer.MAGHRIB to null, Prayer.ISHA to null))
        val s = StreakCalculator.summarise(logs, LocalDate(2026, 11, 5))
        assertEquals(4, s.current)
        assertNull(s.graceUsedOn)
    }

    @Nested
    inner class GraceDay {
        @Test
        fun `one missed day is bridged by grace and does not add to the count`() {
            // Nov 1-3 complete, Nov 4 missed Isyak, Nov 5-6 complete.
            val logs = days(nov1, 6).flatMap { d ->
                if (d == LocalDate(2026, 11, 4)) day(d, except = mapOf(Prayer.ISHA to PrayerStatus.MISSED)) else day(d)
            }
            val s = StreakCalculator.summarise(logs, LocalDate(2026, 11, 6))
            assertEquals(5, s.current)
            assertEquals(LocalDate(2026, 11, 4), s.graceUsedOn)
            assertFalse(s.graceAvailable)
        }

        @Test
        fun `a second miss inside 7 days breaks the streak`() {
            val missed = setOf(LocalDate(2026, 11, 3), LocalDate(2026, 11, 7))
            val logs = days(nov1, 9).flatMap { d -> if (d in missed) emptyList() else day(d) }
            val s = StreakCalculator.summarise(logs, LocalDate(2026, 11, 9))
            assertEquals(2, s.current) // Nov 8, 9
            assertEquals(5, s.best) // Nov 1, 2, (grace 3), 4, 5, 6
        }

        @Test
        fun `grace becomes available again after 7 days`() {
            val missed = setOf(LocalDate(2026, 11, 3), LocalDate(2026, 11, 10)) // exactly 7 days apart
            val logs = days(nov1, 12).flatMap { d -> if (d in missed) emptyList() else day(d) }
            val s = StreakCalculator.summarise(logs, LocalDate(2026, 11, 12))
            assertEquals(10, s.current) // 12 days − 2 grace days
            assertEquals(LocalDate(2026, 11, 10), s.graceUsedOn)
        }

        @Test
        fun `two misses in a row break the streak`() {
            val missed = setOf(LocalDate(2026, 11, 3), LocalDate(2026, 11, 4))
            val logs = days(nov1, 6).flatMap { d -> if (d in missed) emptyList() else day(d) }
            assertEquals(2, StreakCalculator.summarise(logs, LocalDate(2026, 11, 6)).current)
        }

        @Test
        fun `grace cannot start a streak from nothing`() {
            val logs = day(LocalDate(2026, 11, 2)) // Nov 1 has partial logs only
            val partial = day(nov1, except = mapOf(Prayer.FAJR to null))
            val s = StreakCalculator.summarise(partial + logs, LocalDate(2026, 11, 2))
            assertEquals(1, s.current)
            assertNull(s.graceUsedOn)
            assertTrue(s.graceAvailable)
        }
    }

    @Test
    fun `streak runs across a month boundary`() {
        val logs = days(LocalDate(2026, 11, 28), 6).flatMap { day(it) } // 28 Nov → 3 Dec
        assertEquals(6, StreakCalculator.summarise(logs, LocalDate(2026, 12, 3)).current)
    }

    @Test
    fun `streak runs across a year boundary`() {
        val logs = days(LocalDate(2026, 12, 30), 4).flatMap { day(it) }
        assertEquals(4, StreakCalculator.summarise(logs, LocalDate(2027, 1, 2)).current)
    }

    @Test
    fun `qada days keep the streak`() {
        val logs = days(nov1, 3).flatMap { day(it, PrayerStatus.QADA) }
        assertEquals(3, StreakCalculator.summarise(logs, LocalDate(2026, 11, 3)).current)
    }

    @Nested
    inner class Sunnah {
        private val table by lazy {
            MuisTimetable.parse(File(System.getProperty("muis.assets.dir"), "2026.json").readText(), expectedYear = 2026)
        }
        private fun sg(d: Int, h: Int, m: Int) = LocalDateTime(2026, 11, d, h, m).toInstant(SingaporeTimeZone)

        @Test
        fun `duha is syuruk plus 20 until zohor minus 10`() {
            val w = SunnahTimes.duha(table[LocalDate(2026, 11, 29)]!!) // Syuruk 06:52, Zohor 12:55
            assertEquals(sg(29, 7, 12), w.start)
            assertEquals(sg(29, 12, 45), w.end)
        }

        @Test
        fun `last third of the night is computed from maghrib to subuh`() {
            // 28 Nov Maghrib 18:55 → 29 Nov Subuh 05:30 = 635 min; last third = 211m40s before Subuh.
            val w = SunnahTimes.lastThirdOfNight(table[LocalDate(2026, 11, 28)]!!, table[LocalDate(2026, 11, 29)]!!)
            assertEquals(Instant.parse("2026-11-28T17:58:20Z"), w.start) // 05:30 − 3h31m40s = 01:58:20 SG
            assertEquals(sg(29, 5, 30), w.end)
        }

        @Test
        fun `content file matches the code defaults and has a source`() {
            val content = SunnahContent.parse(File("../content/sunnah_times.json").readText())
            assertEquals(SunnahParameters(), content.parameters)
            assertTrue(content.source.contains("asatizah-review"))
        }

        @Test
        fun `planner adds duha and tahajjud only when enabled`() {
            val start = LocalDate(2026, 11, 29)
            val days = (0 until AlarmPlanner.DAYS_NEEDED).map { table[start.plus(DatePeriod(days = it))]!! }
            val now = sg(29, 0, 0)
            assertTrue(AlarmPlanner.plan(now, days, AlarmSettings()).none { it.kind == AlarmKind.DUHA || it.kind == AlarmKind.TAHAJJUD })
            val plan = AlarmPlanner.plan(now, days, AlarmSettings(duhaReminder = true, tahajjudReminder = true))
            assertEquals(7, plan.count { it.kind == AlarmKind.DUHA })
            assertEquals(sg(29, 7, 12), plan.first { it.kind == AlarmKind.DUHA }.triggerAt)
            // First tahajjud needs the previous evening, so it starts on 30 Nov.
            assertEquals(LocalDate(2026, 11, 30), plan.first { it.kind == AlarmKind.TAHAJJUD }.date)
            assertEquals(plan.size, plan.map { it.requestCode }.toSet().size)
        }
    }
}
