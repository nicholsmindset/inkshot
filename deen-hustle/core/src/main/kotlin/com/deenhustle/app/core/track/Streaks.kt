package com.deenhustle.app.core.track

import com.deenhustle.app.core.Prayer
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlin.time.Instant

/** How a prayer was logged (FR-10). Only the user's own record — copy never judges. */
enum class PrayerStatus { ON_TIME, LATE, MOSQUE, QADA, MISSED }

data class PrayerLog(val date: LocalDate, val prayer: Prayer, val status: PrayerStatus, val loggedAt: Instant) {
    init {
        require(prayer.isFard) { "Only fard prayers are tracked: $prayer" }
    }
}

data class StreakSummary(
    /** Counted days in the run that is still alive today. */
    val current: Int,
    val best: Int,
    /** The grace day bridging the current run, if one was used in the last 7 days. */
    val graceUsedOn: LocalDate?,
    /** Whether a grace day is available right now (none used in the rolling 7 days). */
    val graceAvailable: Boolean,
)

/**
 * Streak rules (FR-10), pure and unit-tested:
 *  - A day COUNTS when all 5 fard prayers are logged with any status except MISSED (QADA counts).
 *  - A day that doesn't count can be bridged by ONE grace day per rolling 7 days, if a run is alive.
 *    A grace day keeps the streak alive but does not add to it.
 *  - Today, while still incomplete, neither counts nor breaks the streak (the day isn't over).
 *  - Dates are plain calendar days: month and year boundaries don't matter.
 */
object StreakCalculator {
    const val GRACE_WINDOW_DAYS = 7
    private val FARD = Prayer.entries.filter { it.isFard }.toSet()

    fun dayCounts(logs: Collection<PrayerLog>): Boolean {
        val byPrayer = logs.associateBy { it.prayer }
        return FARD.all { p -> byPrayer[p]?.let { it.status != PrayerStatus.MISSED } == true }
    }

    fun summarise(logs: Collection<PrayerLog>, today: LocalDate): StreakSummary {
        val byDate = logs.groupBy { it.date }
        val first = byDate.keys.minOrNull() ?: return StreakSummary(0, 0, null, graceAvailable = true)
        var run = 0
        var best = 0
        var lastGrace: LocalDate? = null
        var graceInRun: LocalDate? = null

        var d = first
        while (d <= today) {
            val counts = dayCounts(byDate[d].orEmpty())
            when {
                counts -> {
                    run++
                    best = maxOf(best, run)
                }
                d == today -> Unit // still in progress
                run > 0 && (lastGrace == null || lastGrace.daysUntil(d) >= GRACE_WINDOW_DAYS) -> {
                    lastGrace = d
                    graceInRun = d
                }
                else -> {
                    run = 0
                    graceInRun = null
                }
            }
            d = d.plus(DatePeriod(days = 1))
        }
        val available = lastGrace == null || lastGrace.daysUntil(today) >= GRACE_WINDOW_DAYS
        val recentGrace = graceInRun?.takeIf { it.daysUntil(today) < GRACE_WINDOW_DAYS }
        return StreakSummary(run, best, recentGrace, available)
    }
}
