package com.deenhustle.app.core.alarm

import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.core.SingaporeTimeZone
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.offsetAt
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class AlarmPlannerTest {

    private val table by lazy {
        MuisTimetable.parse(File(System.getProperty("muis.assets.dir"), "2026.json").readText(), expectedYear = 2026)
    }

    private fun sg(y: Int, mo: Int, d: Int, h: Int, mi: Int) = LocalDateTime(y, mo, d, h, mi).toInstant(SingaporeTimeZone)

    /** The 8 days the scheduler would load starting at [today]. */
    private fun daysFrom(today: LocalDate): List<PrayerDay> =
        (0 until AlarmPlanner.DAYS_NEEDED).mapNotNull { table[today.plus(DatePeriod(days = it))] }

    @Test
    fun `seven day window holds exactly 35 adhans when starting at midnight`() {
        val now = sg(2026, 11, 29, 0, 0)
        val plan = AlarmPlanner.plan(now, daysFrom(LocalDate(2026, 11, 29)), AlarmSettings())
        assertEquals(35, plan.size)
        assertTrue(plan.all { it.kind == AlarmKind.ADHAN })
        assertEquals(sg(2026, 11, 29, 5, 30), plan.first().triggerAt) // 29 Nov Subuh, MUIS
        assertTrue(plan.last().triggerAt <= now + 7.days)
        assertEquals(LocalDate(2026, 12, 5), plan.last().date) // 5 Dec Isyak; 6 Dec Subuh is past 7 days
    }

    @Test
    fun `alarms are sorted and all strictly in the future`() {
        val now = sg(2026, 11, 29, 13, 0)
        val plan = AlarmPlanner.plan(now, daysFrom(LocalDate(2026, 11, 29)), AlarmSettings())
        assertEquals(plan.sortedBy { it.triggerAt }, plan)
        assertTrue(plan.all { it.triggerAt > now })
    }

    @Test
    fun `day rollover after Isyak - next alarm is tomorrow Subuh and the window extends a day`() {
        val now = sg(2026, 11, 29, 20, 10) // one minute after Isyak 20:09
        val plan = AlarmPlanner.plan(now, daysFrom(LocalDate(2026, 11, 29)), AlarmSettings())
        val first = plan.first()
        assertEquals(Prayer.FAJR, first.prayer)
        assertEquals(LocalDate(2026, 11, 30), first.date)
        assertEquals(LocalDate(2026, 12, 6), plan.last().date) // window ends 6 Dec 20:10
        assertEquals(bruteForceAdhans(now), plan.map { it.triggerAt })
    }

    @Test
    fun `plan equals brute force over the whole year at many start times`() {
        var now = sg(2026, 1, 1, 0, 0)
        val end = sg(2026, 12, 20, 0, 0)
        while (now < end) {
            val today = now.toLocalDateTime(SingaporeTimeZone).date
            assertEquals(bruteForceAdhans(now), AlarmPlanner.plan(now, daysFrom(today), AlarmSettings()).map { it.triggerAt }, "$now")
            now += 61.minutes * 37 // ~38 h steps hit every hour of day over the year
        }
    }

    /** Every fard time in the whole table within (now, now + 7 days], in order. */
    private fun bruteForceAdhans(now: kotlin.time.Instant) =
        table.range(LocalDate(2026, 1, 1), LocalDate(2026, 12, 31))
            .flatMap { d -> Prayer.entries.filter { it.isFard }.map { d.instantOf(it) } }
            .filter { it > now && it <= now + 7.days }
            .sorted()

    @Test
    fun `an alarm exactly at now is not scheduled`() {
        val now = sg(2026, 11, 29, 5, 30)
        val plan = AlarmPlanner.plan(now, daysFrom(LocalDate(2026, 11, 29)), AlarmSettings())
        assertEquals(Prayer.DHUHR, plan.first().prayer)
    }

    @Test
    fun `singapore has no DST - offset is +8 on every day of 2026`() {
        var d = LocalDate(2026, 1, 1)
        while (d.year == 2026) {
            val instant = table[d]!!.instantOf(Prayer.FAJR)
            assertEquals(UtcOffset(hours = 8), SingaporeTimeZone.offsetAt(instant), d.toString())
            d = d.plus(DatePeriod(days = 1))
        }
    }

    @Test
    fun `disabled prayers are skipped and Syuruk never alarms`() {
        val settings = AlarmSettings().with(Prayer.DHUHR, PrayerAlarm(enabled = false))
        val plan = AlarmPlanner.plan(sg(2026, 11, 29, 0, 0), daysFrom(LocalDate(2026, 11, 29)), settings)
        assertEquals(28, plan.size)
        assertTrue(plan.none { it.prayer == Prayer.DHUHR || it.prayer == Prayer.SUNRISE })
        assertThrows<IllegalArgumentException> { AlarmSettings().with(Prayer.SUNRISE, PrayerAlarm()) }
    }

    @Test
    fun `reminder and iqamah offsets are applied around the adhan`() {
        val settings = AlarmSettings(reminderMinutesBefore = 10).with(Prayer.ASR, PrayerAlarm(iqamahOffsetMinutes = 15))
        val plan = AlarmPlanner.plan(sg(2026, 11, 29, 0, 0), daysFrom(LocalDate(2026, 11, 29)), settings)
        val asr = sg(2026, 11, 29, 16, 18)
        val today = plan.filter { it.date == LocalDate(2026, 11, 29) && it.prayer == Prayer.ASR }.associateBy { it.kind }
        assertEquals(asr - 10.minutes, today.getValue(AlarmKind.REMINDER).triggerAt)
        assertEquals(asr, today.getValue(AlarmKind.ADHAN).triggerAt)
        assertEquals(asr + 15.minutes, today.getValue(AlarmKind.IQAMAH).triggerAt)
        assertTrue(today.values.all { it.prayerTime == asr })
        assertEquals(35 + 35 + 7, plan.size)
    }

    @Test
    fun `settings validate reminder and iqamah ranges`() {
        assertThrows<IllegalArgumentException> { AlarmSettings(reminderMinutesBefore = 4) }
        assertThrows<IllegalArgumentException> { AlarmSettings(reminderMinutesBefore = 31) }
        assertThrows<IllegalArgumentException> { PrayerAlarm(iqamahOffsetMinutes = 0) }
    }

    @Test
    fun `request codes are unique within a window and stable across replans`() {
        val settings = AlarmSettings(reminderMinutesBefore = 10).with(Prayer.ISHA, PrayerAlarm(iqamahOffsetMinutes = 10))
        val days = daysFrom(LocalDate(2026, 11, 29))
        val a = AlarmPlanner.plan(sg(2026, 11, 29, 0, 0), days, settings)
        val b = AlarmPlanner.plan(sg(2026, 11, 29, 0, 0), days, settings)
        assertEquals(a.size, a.map { it.requestCode }.toSet().size)
        assertEquals(a.map { it.requestCode }, b.map { it.requestCode })
        assertTrue(a.none { it.requestCode == AlarmRequestCodes.TEST_ADHAN })
        // Same alarm on a later replan keeps its code.
        val later = AlarmPlanner.plan(sg(2026, 11, 30, 0, 0), daysFrom(LocalDate(2026, 11, 30)), settings)
        val dec1FajrA = a.first { it.date == LocalDate(2026, 12, 1) && it.prayer == Prayer.FAJR && it.kind == AlarmKind.ADHAN }
        val dec1FajrB = later.first { it.date == LocalDate(2026, 12, 1) && it.prayer == Prayer.FAJR && it.kind == AlarmKind.ADHAN }
        assertEquals(dec1FajrA.requestCode, dec1FajrB.requestCode)
    }
}
