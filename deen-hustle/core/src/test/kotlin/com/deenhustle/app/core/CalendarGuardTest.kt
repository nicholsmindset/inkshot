package com.deenhustle.app.core

import com.deenhustle.app.core.calendar.BlockTitle
import com.deenhustle.app.core.calendar.CalendarEvent
import com.deenhustle.app.core.calendar.CalendarGuard
import com.deenhustle.app.core.calendar.CalendarGuardSettings
import com.deenhustle.app.core.calendar.ExistingBlock
import com.deenhustle.app.core.calendar.PlannedBlock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class CalendarGuardTest {
    private val table = MuisTimetable.parse(java.io.File(System.getProperty("muis.assets.dir"), "2026.json").readText(), 2026)
    /** Fri 27 Nov 2026 → Thu 3 Dec. */
    private val days = (0 until 7).map { table[LocalDate(2026, 11, 27).plus(DatePeriod(days = it))]!! }
    private val before = LocalDateTime(2026, 11, 27, 0, 0).toInstant(SingaporeTimeZone)
    private val title: (PlannedBlock) -> String = { "${it.prayer.malay} prayer" }

    @Test
    fun plansZohorAndAsarOnWeekdaysOnlyByDefault() {
        val blocks = CalendarGuard.plan(days, CalendarGuardSettings(enabled = true), before)
        // Fri, Mon, Tue, Wed, Thu × 2 prayers.
        assertEquals(10, blocks.size)
        assertTrue(blocks.none { it.date == LocalDate(2026, 11, 28) || it.date == LocalDate(2026, 11, 29) })
        val zohor = blocks.first()
        assertEquals(Prayer.DHUHR, zohor.prayer)
        assertEquals(table[LocalDate(2026, 11, 27)]!!.instantOf(Prayer.DHUHR), zohor.start)
        assertEquals(15.minutes, zohor.end - zohor.start)
    }

    @Test
    fun weekendsAndLengthFollowSettingsAndPastBlocksAreSkipped() {
        val s = CalendarGuardSettings(enabled = true, prayers = setOf(Prayer.MAGHRIB), blockMinutes = 30, weekdaysOnly = false)
        val afterFirstMaghrib = days[0].instantOf(Prayer.MAGHRIB) + 1.minutes
        val blocks = CalendarGuard.plan(days, s, afterFirstMaghrib)
        assertEquals(6, blocks.size)
        assertTrue(blocks.all { it.end - it.start == 30.minutes })
    }

    @Test
    fun syurukAndOutOfRangeLengthsAreRejected() {
        assertThrows<IllegalArgumentException> { CalendarGuardSettings(prayers = setOf(Prayer.SUNRISE)) }
        assertThrows<IllegalArgumentException> { CalendarGuardSettings(blockMinutes = 5) }
    }

    @Test
    fun diffInsertsUpdatesAndDeletesOnlyFutureBlocksInTheWindow() {
        val planned = CalendarGuard.plan(days, CalendarGuardSettings(enabled = true, prayers = setOf(Prayer.DHUHR)), before)
        val first = planned[0]
        val second = planned[1]
        val to = before + 8.days
        val existing = listOf(
            ExistingBlock(1, first.key, first.start, first.end, title(first)), // unchanged
            ExistingBlock(2, second.key, second.start, second.end + 5.minutes, title(second)), // length changed
            ExistingBlock(3, PlannedBlock.keyOf(LocalDate(2026, 11, 30), Prayer.ASR), second.start, second.end, "x"), // no longer wanted
            ExistingBlock(4, first.key, first.start, first.end, title(first)), // duplicate
            ExistingBlock(5, "deenhustle://block/2026-11-01/DHUHR", before - 20.days, before - 20.days + 15.minutes, "old"), // past: kept
        )
        val plan = CalendarGuard.diff(existing, planned, title, before, to)
        assertEquals(planned.drop(2), plan.insert)
        assertEquals(listOf(2L), plan.update.map { it.first.eventId })
        assertEquals(setOf(3L, 4L), plan.delete.map { it.eventId }.toSet())
    }

    @Test
    fun diffIsEmptyOnceTheCalendarMatches() {
        val planned = CalendarGuard.plan(days, CalendarGuardSettings(enabled = true), before)
        val existing = planned.mapIndexed { i, p -> ExistingBlock(i.toLong(), p.key, p.start, p.end, title(p)) }
        assertTrue(CalendarGuard.diff(existing, planned, title, before, before + 8.days).isEmpty)
    }

    @Test
    fun turningTheGuardOffRemovesFutureBlocks() {
        val planned = CalendarGuard.plan(days, CalendarGuardSettings(enabled = true), before)
        val existing = planned.mapIndexed { i, p -> ExistingBlock(i.toLong(), p.key, p.start, p.end, title(p)) }
        assertEquals(existing.size, CalendarGuard.diff(existing, emptyList(), title, before, before + 8.days).delete.size)
    }

    @Test
    fun conflictsIgnoreTouchingAllDayFreeDeclinedAndOwnEvents() {
        val b = CalendarGuard.plan(days.take(1), CalendarGuardSettings(enabled = true, prayers = setOf(Prayer.DHUHR)), before).single()
        fun ev(id: Long, s: Int, e: Int, allDay: Boolean = false, free: Boolean = false, declined: Boolean = false) =
            CalendarEvent(id, "Meeting $id", b.start + s.minutes, b.start + e.minutes, allDay, free, declined)
        val events = listOf(
            ev(1, -60, 0), // ends exactly at Zohor: fine
            ev(2, -30, 5), // runs into the block
            ev(3, 15, 60), // starts exactly when the block ends: fine
            ev(4, 10, 20), // starts inside
            ev(5, -600, 600, allDay = true),
            ev(6, 0, 30, free = true),
            ev(7, 0, 30, declined = true),
            ev(8, 0, 15), // our own block
        )
        val c = CalendarGuard.conflicts(listOf(b), events, ownEventIds = setOf(8))
        assertEquals(listOf(2L, 4L), c.map { it.event.eventId })
    }

    @Test
    fun blockTitleStylesExist() {
        assertEquals(3, BlockTitle.entries.size)
    }
}
