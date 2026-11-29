package com.deenhustle.app.alarms

import android.app.AlarmManager
import android.content.Context
import android.os.Build
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.core.alarm.AlarmPlanner
import com.deenhustle.app.core.alarm.AlarmRequestCodes
import com.deenhustle.app.core.alarm.PlannedAlarm
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
import com.deenhustle.app.data.RamadanRepository
import com.deenhustle.app.data.alarm.AlarmEvent
import com.deenhustle.app.data.alarm.AlarmLogDao
import com.deenhustle.app.data.alarm.AlarmLogEntry
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import com.deenhustle.app.data.alarm.ScheduledAlarmDao
import com.deenhustle.app.data.alarm.ScheduledAlarmEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Adhan and Fajr Rise use setAlarmClock (CLAUDE.md #2); reminders use exact-while-idle. */
val AlarmKind.isAlarmClock: Boolean get() = this == AlarmKind.ADHAN || this == AlarmKind.FAJR_RISE

data class ScheduleResult(val scheduled: Int, val cancelled: Int, val exactAllowed: Boolean, val next: Instant?)

/**
 * Keeps the rolling 7-day adhan schedule in AlarmManager (FR-04). Idempotent: every call computes
 * the full plan, cancels alarms no longer in it, and (re)sets the rest under stable request codes,
 * so calling it any number of times leaves exactly one alarm per planned item.
 *
 * Adhans use setAlarmClock() (CLAUDE.md #2). Reminders and iqamah use exact-while-idle alarms.
 * Without the exact-alarm permission everything degrades to inexact alarms, recorded as
 * `exact = false` and logged as ERROR for Alarm Health (FR-07).
 */
@Singleton
class AdhanScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val prayerTimes: PrayerTimesRepository,
    private val settingsStore: AlarmSettingsStore,
    private val locationSettings: LocationSettings,
    private val scheduledDao: ScheduledAlarmDao,
    private val logDao: AlarmLogDao,
    private val clock: Clock,
    private val ramadan: RamadanRepository,
) {
    private val mutex = Mutex()
    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun reschedule(reason: String): ScheduleResult = mutex.withLock {
        val now = clock.now()
        val settings = settingsStore.current()
        val location = locationSettings.current()
        val today = now.toLocalDateTime(location.timeZone).date
        val days = prayerTimes.getRange(today, today.plus(DatePeriod(days = AlarmPlanner.DAYS_NEEDED - 1)), location)
        val plan = AlarmPlanner.plan(now, days, settings, ramadanDays = ramadan.ramadanDays(days.map { it.date }, settings.ramadan))
        val exactAllowed = canScheduleExactAlarms()

        val wanted = plan.map { it.requestCode }.toSet()
        val stale = scheduledDao.all().filter { it.requestCode !in wanted }
        stale.forEach { cancel(it.requestCode) }

        val rows = plan.map { alarm -> alarm.toEntity(exact = set(alarm, exactAllowed)) }
        scheduledDao.replaceAll(rows)

        val nowMs = now.toEpochMilliseconds()
        logDao.insert(
            rows.map { AlarmLogEntry(event = AlarmEvent.SCHEDULED, kind = it.kind, prayer = it.prayer, date = it.date, triggerAtMillis = it.triggerAtMillis, loggedAtMillis = nowMs) } +
                stale.map { AlarmLogEntry(event = AlarmEvent.CANCELLED, kind = it.kind, prayer = it.prayer, date = it.date, triggerAtMillis = it.triggerAtMillis, loggedAtMillis = nowMs) } +
                AlarmLogEntry(
                    event = if (exactAllowed) AlarmEvent.VERIFIED else AlarmEvent.ERROR,
                    kind = KIND_SCHEDULER, prayer = null, date = null, triggerAtMillis = null, loggedAtMillis = nowMs,
                    detail = "reason=$reason scheduled=${rows.size} cancelled=${stale.size}" + if (exactAllowed) "" else " exact-alarm permission missing: inexact fallback",
                ),
        )
        logDao.deleteOlderThan((now - LOG_RETENTION).toEpochMilliseconds())
        ScheduleResult(rows.size, stale.size, exactAllowed, plan.firstOrNull()?.triggerAt)
    }

    /** "Test adhan in 1 minute" (FR-07). Uses the Fajr path so the full-screen intent is exercised too. */
    suspend fun scheduleTestAdhan(delay: Duration = 1.minutes, prayer: Prayer = Prayer.FAJR): Instant {
        val at = clock.now() + delay
        val today = at.toLocalDateTime(locationSettings.current().timeZone).date
        val fired = FiredAlarm(AlarmRequestCodes.TEST_ADHAN, kind = null, prayer = prayer, date = today, triggerAt = at, prayerTime = at)
        val pi = AlarmIntents.firePendingIntent(context, fired)
        val exact = try {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at.toEpochMilliseconds(), AlarmIntents.showToday(context)), pi)
            true
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilliseconds(), pi)
            false
        }
        logDao.insert(listOf(AlarmLogEntry(event = AlarmEvent.SCHEDULED, kind = KIND_TEST, prayer = prayer.name, date = today.toString(), triggerAtMillis = at.toEpochMilliseconds(), loggedAtMillis = clock.now().toEpochMilliseconds(), detail = "exact=$exact")))
        return at
    }

    /** Returns true if set as an exact alarm. */
    private fun set(alarm: PlannedAlarm, exactAllowed: Boolean): Boolean {
        val pi = AlarmIntents.firePendingIntent(context, alarm)
        val at = alarm.triggerAt.toEpochMilliseconds()
        return try {
            when {
                alarm.kind.isAlarmClock && exactAllowed -> {
                    alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, AlarmIntents.showToday(context)), pi)
                    true
                }
                exactAllowed -> {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                    true
                }
                else -> {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                    false
                }
            }
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            false
        }
    }

    private fun cancel(requestCode: Int) {
        AlarmIntents.existingFirePendingIntent(context, requestCode)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    private fun PlannedAlarm.toEntity(exact: Boolean) = ScheduledAlarmEntity(
        requestCode = requestCode,
        kind = kind.name,
        prayer = prayer.name,
        date = date.toString(),
        triggerAtMillis = triggerAt.toEpochMilliseconds(),
        prayerTimeMillis = prayerTime.toEpochMilliseconds(),
        exact = exact,
    )

    /** Fajr Rise snooze or "Test Fajr Rise in 1 minute" (FR-08): a one-off alarm clock. */
    suspend fun scheduleFajrRise(at: Instant, snoozeCount: Int, requestCode: Int) {
        val today = at.toLocalDateTime(locationSettings.current().timeZone).date
        val fired = FiredAlarm(requestCode, AlarmKind.FAJR_RISE, Prayer.FAJR, today, at, at, snoozeCount)
        val pi = AlarmIntents.firePendingIntent(context, fired)
        try {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at.toEpochMilliseconds(), AlarmIntents.showToday(context)), pi)
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilliseconds(), pi)
        }
        logDao.insert(listOf(AlarmLogEntry(event = AlarmEvent.SCHEDULED, kind = AlarmKind.FAJR_RISE.name, prayer = Prayer.FAJR.name, date = today.toString(), triggerAtMillis = at.toEpochMilliseconds(), loggedAtMillis = clock.now().toEpochMilliseconds(), detail = "snooze=$snoozeCount code=$requestCode")))
    }

    suspend fun scheduleTestFajrRise(delay: Duration = 1.minutes) =
        scheduleFajrRise(clock.now() + delay, snoozeCount = 0, requestCode = AlarmRequestCodes.TEST_FAJR_RISE)

    companion object {
        const val KIND_SCHEDULER = "SCHEDULER"
        const val KIND_TEST = "TEST"
        val LOG_RETENTION = 30.days
    }
}
