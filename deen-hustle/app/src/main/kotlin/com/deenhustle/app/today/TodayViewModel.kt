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
data class TodayRow(val prayer: Prayer, val time: Instant, val mode: AlertMode?, val enabled: Boolean, val isCurrent: Boolean)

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
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val prayerTimes: PrayerTimesRepository,
    locationSettings: LocationSettings,
    displaySettings: DisplaySettingsStore,
    private val alarmSettings: AlarmSettingsStore,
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

    val state: StateFlow<TodayState?> = combine(ticker, locationSettings.location, displaySettings.settings, alarmSettings.settings) { now, loc, display, alarms ->
        Inputs(now, loc, display.nameStyle, alarms)
    }.mapLatest { build(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private data class Inputs(val now: Instant, val location: PrayerLocation, val style: NameStyle, val alarms: AlarmSettings)

    private suspend fun build(i: Inputs): TodayState {
        val zone = i.location.timeZone
        val date = i.now.toLocalDateTime(zone).date
        val y = prayerTimes.getDay(date.minus(DatePeriod(days = 1)), i.location)
        val t = prayerTimes.getDay(date, i.location)
        val n = prayerTimes.getDay(date.plus(DatePeriod(days = 1)), i.location)
        val moment = PrayerClock.moment(i.now, y, t, n)
        val rows = Prayer.entries.map { p ->
            TodayRow(
                prayer = p,
                time = t.instantOf(p),
                mode = if (p.isFard) i.alarms[p].mode else null,
                enabled = p.isFard && i.alarms[p].enabled,
                isCurrent = moment.current?.let { it.prayer == p && it.start == t.instantOf(p) } == true,
            )
        }
        val dataset = if (t.source == com.deenhustle.app.core.TimesSource.MUIS) prayerTimes.datasetInfo(date) else null
        return TodayState(date, HijriCalendar.from(date), zone, i.style, moment, t, rows, i.location, dataset)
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
