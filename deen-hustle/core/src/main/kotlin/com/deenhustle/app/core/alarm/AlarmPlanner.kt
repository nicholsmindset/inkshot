package com.deenhustle.app.core.alarm

import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.core.track.SunnahParameters
import com.deenhustle.app.core.track.SunnahTimes
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * DUHA and TAHAJJUD are optional Sunnah reminders (FR-10); their `prayer` is the adjacent fard prayer.
 * FAJR_RISE is the Fajr alarm clock (FR-08), at Subuh + offset; scheduled with setAlarmClock like ADHAN.
 * TARAWIH is the optional Ramadan reminder after Isyak (v2 Prompt 11), only on [ramadanDays].
 */
enum class AlarmKind { ADHAN, REMINDER, IQAMAH, DUHA, TAHAJJUD, FAJR_RISE, TARAWIH }

/** One alarm to hand to AlarmManager. [requestCode] is stable, so rescheduling replaces, never duplicates. */
data class PlannedAlarm(
    val kind: AlarmKind,
    val prayer: Prayer,
    val date: LocalDate,
    val triggerAt: Instant,
    /** The prayer's own time (equals [triggerAt] for ADHAN); for DUHA/TAHAJJUD, when the window ends. */
    val prayerTime: Instant,
) {
    val requestCode: Int get() = AlarmRequestCodes.of(kind, prayer, date)
}

object AlarmRequestCodes {
    private const val BASE = 1_000_000
    private const val DAY_SLOTS = 10_000 // unique for ~27 years of dates

    /** Reserved for "Test adhan in 1 minute". */
    const val TEST_ADHAN = 999_001

    /** Reserved for a Fajr Rise snooze (only one can be pending). */
    const val FAJR_RISE_SNOOZE = 999_002

    /** Reserved for "Test Fajr Rise in 1 minute". */
    const val TEST_FAJR_RISE = 999_003

    /** True for alarms from the rolling plan (not tests or snoozes). */
    fun isPlanned(code: Int): Boolean = code >= BASE

    fun of(kind: AlarmKind, prayer: Prayer, date: LocalDate): Int =
        BASE + date.toEpochDays().mod(DAY_SLOTS) * 100 + kind.ordinal * 10 + prayer.ordinal
}

/**
 * Pure scheduling maths (FR-04, FR-06). Given the prayer days that cover the window, returns every
 * alarm that should fire in (now, now + [WINDOW]], sorted by trigger time.
 */
object AlarmPlanner {
    /** Rolling schedule length (CLAUDE.md: keep a rolling 7-day schedule). */
    val WINDOW = 7.days

    /** How many calendar days of prayer times [plan] needs, starting at today (local). */
    const val DAYS_NEEDED = 8

    fun plan(
        now: Instant,
        days: List<PrayerDay>,
        settings: AlarmSettings,
        sunnah: SunnahParameters = SunnahParameters(),
        ramadanDays: Set<LocalDate> = emptySet(),
    ): List<PlannedAlarm> {
        val end = now + WINDOW
        val out = ArrayList<PlannedAlarm>()
        for (day in days) {
            for (prayer in Prayer.entries) {
                if (!prayer.isFard) continue
                val alarm = settings[prayer]
                if (!alarm.enabled) continue
                val at = day.instantOf(prayer)
                out += PlannedAlarm(AlarmKind.ADHAN, prayer, day.date, at, at)
                settings.reminderMinutesBefore?.let { out += PlannedAlarm(AlarmKind.REMINDER, prayer, day.date, at - it.minutes, at) }
                alarm.iqamahOffsetMinutes?.let { out += PlannedAlarm(AlarmKind.IQAMAH, prayer, day.date, at + it.minutes, at) }
            }
        }
        if (settings.fajrRise.enabled) {
            for (day in days) {
                val subuh = day.instantOf(Prayer.FAJR)
                out += PlannedAlarm(AlarmKind.FAJR_RISE, Prayer.FAJR, day.date, subuh + settings.fajrRise.offsetMinutes.minutes, subuh)
            }
        }
        if (settings.ramadan.tarawihReminder) {
            for (day in days) {
                if (day.date !in ramadanDays) continue
                val isha = day.instantOf(Prayer.ISHA)
                out += PlannedAlarm(AlarmKind.TARAWIH, Prayer.ISHA, day.date, isha + settings.ramadan.tarawihMinutesAfterIsha.minutes, isha)
            }
        }
        days.forEachIndexed { i, day ->
            if (settings.duhaReminder) {
                val duha = SunnahTimes.duha(day, sunnah)
                out += PlannedAlarm(AlarmKind.DUHA, Prayer.DHUHR, day.date, duha.start, prayerTime = duha.end)
            }
            if (settings.tahajjudReminder && i > 0) {
                val night = SunnahTimes.lastThirdOfNight(days[i - 1], day)
                out += PlannedAlarm(AlarmKind.TAHAJJUD, Prayer.FAJR, day.date, night.start, prayerTime = night.end)
            }
        }
        return out.filter { it.triggerAt > now && it.triggerAt <= end }.sortedBy { it.triggerAt }
    }
}
