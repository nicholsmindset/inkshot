package com.deenhustle.app.core.calendar

import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerDay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Calendar guard (v2 Prompt 13, a Plus feature). Works only with calendars already on the phone
 * (Android's calendar provider): no internet, no sign-in. Blocks are written to the one calendar the
 * user picks; that calendar's own app may sync them, like any event the user adds.
 */
@Serializable
enum class BlockTitle {
    /** "Zohor prayer" */
    PRAYER,
    /** "Break" — doesn't say why. */
    BREAK,
    /** "Busy" — says nothing. */
    BUSY,
}

@Serializable
data class CalendarGuardSettings(
    val enabled: Boolean = false,
    /** Android CalendarContract calendar id. Null until the user picks one. */
    val calendarId: Long? = null,
    val prayers: Set<Prayer> = setOf(Prayer.DHUHR, Prayer.ASR),
    val blockMinutes: Int = 15,
    /** Monday–Friday only (Singapore work week). */
    val weekdaysOnly: Boolean = true,
    val title: BlockTitle = BlockTitle.PRAYER,
) {
    init {
        require(blockMinutes in BLOCK_RANGE) { "block must be $BLOCK_RANGE minutes" }
        require(prayers.all { it.isFard }) { "Syuruk is not a prayer to block" }
    }

    companion object {
        val BLOCK_RANGE = 10..30
        const val DAYS_AHEAD = 7
    }
}

/** A block the app wants in the calendar. [key] identifies it across syncs (stored on the event). */
data class PlannedBlock(val date: LocalDate, val prayer: Prayer, val start: Instant, val end: Instant) {
    val key: String get() = keyOf(date, prayer)

    companion object {
        fun keyOf(date: LocalDate, prayer: Prayer) = "deenhustle://block/$date/${prayer.name}"
    }
}

/** A block already in the calendar, written by this app earlier. */
data class ExistingBlock(val eventId: Long, val key: String, val start: Instant, val end: Instant, val title: String)

/** Any event on the phone's calendars, as needed for overlap checks. */
data class CalendarEvent(
    val eventId: Long,
    val title: String,
    val start: Instant,
    val end: Instant,
    val allDay: Boolean = false,
    /** "Show as free" events never clash. */
    val free: Boolean = false,
    /** Meetings the user declined never clash. */
    val declined: Boolean = false,
)

data class Conflict(val block: PlannedBlock, val event: CalendarEvent)

data class SyncPlan(val insert: List<PlannedBlock>, val update: List<Pair<ExistingBlock, PlannedBlock>>, val delete: List<ExistingBlock>) {
    val isEmpty get() = insert.isEmpty() && update.isEmpty() && delete.isEmpty()
}

object CalendarGuard {
    private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    /** Blocks start at the prayer's time and last [CalendarGuardSettings.blockMinutes]. Past blocks are not planned. */
    fun plan(days: List<PrayerDay>, settings: CalendarGuardSettings, now: Instant): List<PlannedBlock> =
        days.filter { !settings.weekdaysOnly || it.date.dayOfWeek !in WEEKEND }
            .flatMap { day ->
                Prayer.entries.filter { it in settings.prayers }.map { p ->
                    val start = day.instantOf(p)
                    PlannedBlock(day.date, p, start, start + settings.blockMinutes.minutes)
                }
            }
            .filter { it.start > now }

    /**
     * What to change so the calendar matches [planned]. Only future blocks inside [from, to) are touched;
     * blocks the user has already lived through stay as a record.
     */
    fun diff(existing: List<ExistingBlock>, planned: List<PlannedBlock>, titleOf: (PlannedBlock) -> String, now: Instant, to: Instant): SyncPlan {
        val mine = existing.filter { it.start > now && it.start < to }
        val byKey = mine.groupBy { it.key }
        val plannedKeys = planned.map { it.key }.toSet()
        val insert = planned.filter { it.key !in byKey }
        val update = planned.mapNotNull { p ->
            val e = byKey[p.key]?.first() ?: return@mapNotNull null
            if (e.start != p.start || e.end != p.end || e.title != titleOf(p)) e to p else null
        }
        // Duplicates (same key twice) and blocks no longer wanted are removed.
        val delete = mine.filter { it.key !in plannedKeys } + byKey.values.flatMap { it.drop(1) }
        return SyncPlan(insert, update, delete)
    }

    /** Meetings that overlap a block. Touching edges (a meeting ending exactly at the prayer) is not a clash. */
    fun conflicts(blocks: List<PlannedBlock>, events: List<CalendarEvent>, ownEventIds: Set<Long>): List<Conflict> =
        blocks.flatMap { b ->
            events.filter { e ->
                e.eventId !in ownEventIds && !e.allDay && !e.free && !e.declined && e.start < b.end && e.end > b.start
            }.map { Conflict(b, it) }
        }.sortedBy { it.block.start }
}
