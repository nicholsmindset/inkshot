package com.deenhustle.app.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.core.HijriCalendar
import com.deenhustle.app.core.HijriDate
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerClock
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.PrayerMoment
import com.deenhustle.app.core.alarm.AlarmSettings
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.track.PrayerLog
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.data.track.TrackerRepository
import com.deenhustle.app.data.RamadanRepository
import com.deenhustle.app.core.ramadan.FastStatus
import com.deenhustle.app.core.ramadan.RamadanCalendar
import com.deenhustle.app.core.ramadan.RamadanClock
import com.deenhustle.app.core.ramadan.RamadanDay
import com.deenhustle.app.core.ramadan.RamadanTarget
import com.deenhustle.app.core.ramadan.RamadanTimes
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import com.deenhustle.app.data.muis.MuisDatasetInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant

/** One line in Today's day list. [mode] is null for Syuruk (never alarms). */
data class TodayRow(
    val prayer: Prayer,
    val time: Instant,
    val mode: AlertMode?,
    val enabled: Boolean,
    val isCurrent: Boolean,
    /** What the user logged for this prayer today (FR-10), or null. Always null for Syuruk. */
    val status: PrayerStatus? = null,
)

data class TodayState(
    val date: LocalDate,
    val hijri: HijriDate,
    val zone: TimeZone,
    val nameStyle: NameStyle,
    val moment: PrayerMoment,
    val today: PrayerDay,
    val rows: List<TodayRow>,
    val location: PrayerLocation,
    /** MUIS provenance for today's year, or null when today's times are calculated. */
    val dataset: MuisDatasetInfo?,
    /** Ramadan mode (v2 Prompt 11), or null when it isn't showing. */
    val ramadan: RamadanUi? = null,
)

data class RamadanUi(
    /** Null when Ramadan mode is forced ON outside Ramadan. */
    val day: RamadanDay?,
    val times: RamadanTimes,
    val target: RamadanTarget,
    val targetAt: Instant,
    val fast: FastStatus?,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val prayerTimes: PrayerTimesRepository,
    locationSettings: LocationSettings,
    displaySettings: DisplaySettingsStore,
    private val alarmSettings: AlarmSettingsStore,
    private val tracker: TrackerRepository,
    private val ramadanRepo: RamadanRepository,
    private val clock: Clock,
) : ViewModel() {

    /** Ticks on every whole second for the countdown. */
    private val ticker: Flow<Instant> = flow {
        while (true) {
            val now = clock.now()
            emit(now)
            delay(1_000 - now.toEpochMilliseconds() % 1_000)
        }
    }

    private val fasts = tracker.fastsBetween(LocalDate(2000, 1, 1), LocalDate(2100, 1, 1))

    val state: StateFlow<TodayState?> = combine(
        combine(ticker, locationSettings.location, displaySettings.settings) { now, loc, display -> Triple(now, loc, display) },
        alarmSettings.settings, tracker.allLogs, fasts,
    ) { (now, loc, display), alarms, logs, fastMap ->
        Inputs(now, loc, display.nameStyle, alarms, logs, fastMap)
    }.mapLatest { build(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private data class Inputs(
        val now: Instant,
        val location: PrayerLocation,
        val style: NameStyle,
        val alarms: AlarmSettings,
        val logs: List<PrayerLog>,
        val fasts: Map<LocalDate, FastStatus>,
    )

    private suspend fun build(i: Inputs): TodayState {
        val zone = i.location.timeZone
        val date = i.now.toLocalDateTime(zone).date
        val y = prayerTimes.getDay(date.minus(DatePeriod(days = 1)), i.location)
        val t = prayerTimes.getDay(date, i.location)
        val n = prayerTimes.getDay(date.plus(DatePeriod(days = 1)), i.location)
        val moment = PrayerClock.moment(i.now, y, t, n)
        val logged = i.logs.filter { it.date == date }.associate { it.prayer to it.status }
        val rows = Prayer.entries.map { p ->
            TodayRow(
                prayer = p,
                time = t.instantOf(p),
                mode = if (p.isFard) i.alarms[p].mode else null,
                enabled = p.isFard && i.alarms[p].enabled,
                isCurrent = moment.current?.let { it.prayer == p && it.start == t.instantOf(p) } == true,
                status = logged[p],
            )
        }
        val dataset = if (t.source == com.deenhustle.app.core.TimesSource.MUIS) prayerTimes.datasetInfo(date) else null
        val content = ramadanRepo.content
        val ramadan = if (RamadanCalendar.active(date, i.alarms.ramadan, content)) {
            val (target, at) = RamadanClock.next(i.now, t, n, content)
            RamadanUi(RamadanCalendar.dayOf(date, i.alarms.ramadan, content), RamadanClock.times(t, content), target, at, i.fasts[date])
        } else {
            null
        }
        return TodayState(date, HijriCalendar.from(date), zone, i.style, moment, t, rows, i.location, dataset, ramadan)
    }

    /** Log (or with null, clear) today's [prayer] from the Today list (FR-10). */
    fun log(prayer: Prayer, status: PrayerStatus?) {
        if (!prayer.isFard) return
        viewModelScope.launch {
            val s = state.value ?: return@launch
            // The open window's prayer is dated by when the window started (Isyak at 01:00 → yesterday).
            val date = PrayerClock.loggableNow(s.moment, s.zone)?.takeIf { it.first == prayer }?.second ?: s.date
            if (status == null) tracker.clear(date, prayer) else tracker.log(date, prayer, status)
        }
    }

    /** Ramadan (v2 Prompt 11): log today's fast, or with null clear it. */
    fun logFast(status: FastStatus?) {
        viewModelScope.launch {
            val date = state.value?.date ?: return@launch
            tracker.logFast(date, status)
        }
    }

    /** Tap on a prayer's mode icon: SOUND → VIBRATE → SILENT → SOUND (FR-05). Read at fire time, so no reschedule. */
    fun cycleMode(prayer: Prayer) {
        if (!prayer.isFard) return
        viewModelScope.launch {
            alarmSettings.update { s ->
                val next = when (s[prayer].mode) {
                    AlertMode.SOUND -> AlertMode.VIBRATE
                    AlertMode.VIBRATE -> AlertMode.SILENT
                    AlertMode.SILENT -> AlertMode.SOUND
                }
                s.with(prayer, s[prayer].copy(mode = next))
            }
        }
    }
}
