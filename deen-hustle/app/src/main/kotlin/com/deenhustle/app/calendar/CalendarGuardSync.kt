package com.deenhustle.app.calendar

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.deenhustle.app.R
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.core.calendar.BlockTitle
import com.deenhustle.app.core.calendar.CalendarGuard
import com.deenhustle.app.core.calendar.CalendarGuardSettings
import com.deenhustle.app.core.calendar.Conflict
import com.deenhustle.app.core.calendar.PlannedBlock
import com.deenhustle.app.core.displayName
import com.deenhustle.app.data.CalendarGuardStore
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
import com.deenhustle.app.plus.PlusRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

enum class GuardStatus { OFF, NEEDS_PLUS, NEEDS_PERMISSION, NEEDS_CALENDAR, ON }

data class GuardOutcome(
    val status: GuardStatus,
    val conflicts: List<Conflict> = emptyList(),
    val inserted: Int = 0,
    val updated: Int = 0,
    val deleted: Int = 0,
)

/**
 * The sync rules, independent of Hilt and Android strings so they can be tested with a fake calendar.
 * Blocks are only ever added for the next [CalendarGuardSettings.DAYS_AHEAD] days; past blocks are left
 * alone; when the guard is off (or Plus has lapsed) future blocks are removed.
 */
class CalendarGuardEngine(private val calendar: DeviceCalendar) {

    fun sync(
        settings: CalendarGuardSettings,
        plusActive: Boolean,
        days: List<PrayerDay>,
        zone: TimeZone,
        now: Instant,
        titleOf: (PlannedBlock) -> String,
        description: String,
    ): GuardOutcome {
        if (!calendar.hasPermission()) return GuardOutcome(if (settings.enabled) GuardStatus.NEEDS_PERMISSION else GuardStatus.OFF)
        val to = now + (CalendarGuardSettings.DAYS_AHEAD + 1).days
        val target = settings.calendarId?.takeIf { id -> calendar.writableCalendars().any { it.id == id } }
        val status = when {
            !settings.enabled -> GuardStatus.OFF
            !plusActive -> GuardStatus.NEEDS_PLUS
            target == null -> GuardStatus.NEEDS_CALENDAR
            else -> GuardStatus.ON
        }
        val planned = if (status == GuardStatus.ON) CalendarGuard.plan(days, settings, now) else emptyList()
        val own = calendar.ownBlocks()
        val inTarget = own.filter { it.first == target }.map { it.second }
        val elsewhere = own.filter { it.first != target }.map { it.second }.filter { it.start > now && it.start < to }
        val plan = CalendarGuard.diff(inTarget, planned, titleOf, now, to)

        fun event(p: PlannedBlock) = BlockEvent(p.key, titleOf(p), description, p.start, p.end)
        (plan.delete + elsewhere).forEach { calendar.delete(it.eventId) }
        plan.update.forEach { (e, p) -> calendar.update(e.eventId, event(p), zone) }
        var inserted = 0
        if (target != null) plan.insert.forEach { if (calendar.insert(target, event(it), zone) != null) inserted++ }

        val ownIds = calendar.ownBlocks().map { it.second.eventId }.toSet()
        val conflicts = if (planned.isEmpty()) emptyList() else CalendarGuard.conflicts(planned, calendar.events(now, to), ownIds)
        return GuardOutcome(status, conflicts, inserted, plan.update.size, plan.delete.size + elsewhere.size)
    }
}

@Singleton
class CalendarGuardSync @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val calendar: DeviceCalendar,
    private val store: CalendarGuardStore,
    private val plus: PlusRepository,
    private val prayerTimes: PrayerTimesRepository,
    private val locationSettings: LocationSettings,
    private val display: DisplaySettingsStore,
    private val clock: Clock,
) {
    private val engine = CalendarGuardEngine(calendar)
    private val lock = Mutex()

    suspend fun sync(): GuardOutcome = lock.withLock {
        withContext(Dispatchers.IO) {
            val settings = store.current()
            val location = locationSettings.location.first()
            val zone = location.timeZone
            val now = clock.now()
            val today = now.toLocalDateTime(zone).date
            val days = (0..CalendarGuardSettings.DAYS_AHEAD).map { prayerTimes.getDay(today.plus(DatePeriod(days = it)), location) }
            val style = display.settings.first().nameStyle
            try {
                engine.sync(settings, plus.active.first(), days, zone, now, { titleOf(it, settings.title, style) }, context.getString(R.string.guard_event_description))
            } catch (e: SecurityException) {
                Log.w(TAG, "Calendar permission revoked mid-sync", e)
                GuardOutcome(GuardStatus.NEEDS_PERMISSION)
            }
        }
    }

    private fun titleOf(b: PlannedBlock, title: BlockTitle, style: NameStyle): String = when (title) {
        BlockTitle.PRAYER -> context.getString(R.string.guard_title_prayer, b.prayer.displayName(style))
        BlockTitle.BREAK -> context.getString(R.string.guard_title_break)
        BlockTitle.BUSY -> context.getString(R.string.guard_title_busy)
    }

    companion object {
        private const val TAG = "CalendarGuard"
        private const val WORK = "calendar-guard"

        /** Keeps the 7-day window topped up even if the app isn't opened. */
        fun ensurePeriodic(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<CalendarGuardWorker>(12, TimeUnit.HOURS).build(),
            )
        }
    }
}

@HiltWorker
class CalendarGuardWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sync: CalendarGuardSync,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        sync.sync()
        return Result.success()
    }
}
