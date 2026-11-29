package com.deenhustle.app

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.calendar.BlockEvent
import com.deenhustle.app.calendar.CalendarGuardContent
import com.deenhustle.app.calendar.CalendarGuardEngine
import com.deenhustle.app.calendar.DeviceCalendar
import com.deenhustle.app.calendar.GuardOutcome
import com.deenhustle.app.calendar.GuardStatus
import com.deenhustle.app.calendar.GuardUi
import com.deenhustle.app.calendar.PhoneCalendar
import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.calendar.BlockTitle
import com.deenhustle.app.core.calendar.CalendarEvent
import com.deenhustle.app.core.calendar.CalendarGuard
import com.deenhustle.app.core.calendar.CalendarGuardSettings
import com.deenhustle.app.core.calendar.Conflict
import com.deenhustle.app.core.calendar.ExistingBlock
import com.deenhustle.app.core.calendar.PlannedBlock
import com.deenhustle.app.ui.theme.DeenHustleTheme
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** An in-memory phone calendar provider. */
private class FakeCalendar : DeviceCalendar {
    var permission = true
    val calendars = mutableListOf(PhoneCalendar(1, "Work", "me@work.example"), PhoneCalendar(2, "Personal", "me@home.example"))
    data class Stored(val calendarId: Long, val id: Long, val key: String?, val title: String, val start: Instant, val end: Instant)
    val events = mutableListOf<Stored>()
    private var nextId = 100L
    var writes = 0

    override fun hasPermission() = permission
    override fun writableCalendars() = calendars.toList()
    override fun ownBlocks() = events.filter { it.key != null }.map { it.calendarId to ExistingBlock(it.id, it.key!!, it.start, it.end, it.title) }
    override fun events(from: Instant, to: Instant) = events.filter { it.start < to && it.end > from }.map { CalendarEvent(it.id, it.title, it.start, it.end) }
    override fun insert(calendarId: Long, block: BlockEvent, zone: TimeZone): Long {
        writes++
        return nextId++.also { events += Stored(calendarId, it, block.key, block.title, block.start, block.end) }
    }
    override fun update(eventId: Long, block: BlockEvent, zone: TimeZone) {
        writes++
        val i = events.indexOfFirst { it.id == eventId }
        events[i] = events[i].copy(title = block.title, start = block.start, end = block.end)
    }
    override fun delete(eventId: Long) { writes++; events.removeAll { it.id == eventId } }
    fun meeting(title: String, start: Instant, end: Instant) { events += Stored(1, nextId++, null, title, start, end) }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CalendarGuardEngineTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val table by lazy { MuisTimetable.parse(context.assets.open("muis/2026.json").bufferedReader().readText(), 2026) }
    /** Sun 29 Nov 2026, 08:00 — the window runs Mon 30 Nov to Fri 4 Dec on weekdays. */
    private val now = LocalDateTime(2026, 11, 29, 8, 0).toInstant(SingaporeTimeZone)
    private val days by lazy { (0..7).map { table[LocalDate(2026, 11, 29).plus(DatePeriod(days = it))]!! } }
    private val cal = FakeCalendar()
    private val engine = CalendarGuardEngine(cal)
    private val on = CalendarGuardSettings(enabled = true, calendarId = 1)
    private val title: (PlannedBlock) -> String = { "${it.prayer.malay} prayer" }

    private fun sync(s: CalendarGuardSettings = on, plus: Boolean = true, at: Instant = now) =
        engine.sync(s, plus, days, SingaporeTimeZone, at, title, "Added by Deen Hustle.")

    @Test
    fun addsZohorAndAsarBlocksForTheWorkWeekAndIsIdempotent() {
        val first = sync()
        assertEquals(GuardStatus.ON, first.status)
        // Prayer data runs Sun 29 Nov–Sun 6 Dec, so the weekdays are Mon 30 Nov–Fri 4 Dec: 5 days × Zohor + Asar.
        assertEquals(10, first.inserted)
        assertTrue(cal.events.all { it.calendarId == 1L && it.title.endsWith("prayer") })
        val writes = cal.writes
        val second = sync()
        assertEquals(0, second.inserted + second.updated + second.deleted)
        assertEquals(writes, cal.writes)
    }

    @Test
    fun reportsMeetingsThatClashButNotItsOwnBlocks() {
        val zohor = table[LocalDate(2026, 12, 1)]!!.instantOf(Prayer.DHUHR)
        cal.meeting("Quarterly review", zohor - 30.minutes, zohor + 30.minutes)
        cal.meeting("Lunch", zohor - 90.minutes, zohor) // ends exactly at Zohor
        val out = sync()
        assertEquals(listOf("Quarterly review"), out.conflicts.map { it.event.title })
        assertEquals(Prayer.DHUHR, out.conflicts.single().block.prayer)
    }

    @Test
    fun changingCalendarMovesFutureBlocks() {
        sync()
        val out = sync(on.copy(calendarId = 2))
        assertEquals(10, out.deleted)
        assertEquals(10, out.inserted)
        assertTrue(cal.events.all { it.calendarId == 2L })
    }

    @Test
    fun turningOffOrLosingPlusRemovesOnlyFutureBlocks() {
        sync()
        // Wednesday afternoon: Mon–Wed Zohor blocks are in the past.
        val wed = LocalDateTime(2026, 12, 2, 15, 0).toInstant(SingaporeTimeZone)
        val out = sync(plus = false, at = wed)
        assertEquals(GuardStatus.NEEDS_PLUS, out.status)
        assertTrue(cal.events.isNotEmpty())
        assertTrue(cal.events.all { it.start <= wed })
        sync(on.copy(enabled = false), at = wed)
        assertTrue(cal.events.all { it.start <= wed })
    }

    @Test
    fun withoutPermissionNothingIsTouched() {
        cal.permission = false
        assertEquals(GuardStatus.NEEDS_PERMISSION, sync().status)
        assertEquals(0, cal.writes)
    }

    @Test
    fun aRemovedCalendarAsksForANewOne() {
        sync()
        cal.calendars.removeAll { it.id == 1L }
        val out = sync()
        assertEquals(GuardStatus.NEEDS_CALENDAR, out.status)
        assertEquals(0, out.inserted)
    }

    @Test
    fun blockTitleChangesUpdateInPlace() {
        sync()
        val out = engine.sync(on.copy(title = BlockTitle.BUSY), true, days, SingaporeTimeZone, now, { "Busy" }, "")
        assertEquals(10, out.updated)
        assertTrue(cal.events.all { it.title == "Busy" })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CalendarGuardUiTest {
    @get:Rule val compose = createComposeRule()
    private val start = LocalDateTime(2026, 12, 1, 12, 58).toInstant(SingaporeTimeZone)
    private val conflict = Conflict(
        PlannedBlock(LocalDate(2026, 12, 1), Prayer.DHUHR, start, start + 15.minutes),
        CalendarEvent(9, "Quarterly review", start - 28.minutes, start + 32.minutes),
    )

    @Test
    fun withoutPlusTheScreenShowsTheLockedCard() {
        compose.setContent { DeenHustleTheme { CalendarGuardContent(GuardUi(plusActive = false)) } }
        compose.onNodeWithText("This is a Plus feature", substring = true).assertIsDisplayed()
        compose.onNodeWithText("See Plus").assertIsDisplayed()
    }

    @Test
    fun membersPickACalendarAndSeeClashes() {
        var picked = 0L
        var title: BlockTitle? = null
        val ui = GuardUi(
            settings = CalendarGuardSettings(enabled = true, calendarId = 1),
            plusActive = true, hasPermission = true,
            calendars = listOf(PhoneCalendar(1, "Work", "me@work.example"), PhoneCalendar(2, "Personal", "me@home.example")),
            outcome = GuardOutcome(GuardStatus.ON, listOf(conflict)),
            nameStyle = NameStyle.MALAY,
        )
        compose.setContent { DeenHustleTheme { CalendarGuardContent(ui, onPickCalendar = { picked = it }, onTitle = { title = it }) } }
        compose.onNodeWithText("Blocks are kept up to date for the next 7 days.").assertIsDisplayed()
        compose.onNodeWithText("Personal").performScrollTo().performClick()
        assertEquals(2L, picked)
        compose.onNodeWithText("Busy").performScrollTo().performClick()
        assertEquals(BlockTitle.BUSY, title)
        compose.onNodeWithText("Zohor at 12:58", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Clashes with \"Quarterly review\" (12:30–13:30)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun plannedKeysAreStable() {
        assertEquals("deenhustle://block/2026-12-01/DHUHR", PlannedBlock.keyOf(LocalDate(2026, 12, 1), Prayer.DHUHR))
        assertTrue(CalendarGuard.plan(emptyList(), CalendarGuardSettings(), start).isEmpty())
    }
}
