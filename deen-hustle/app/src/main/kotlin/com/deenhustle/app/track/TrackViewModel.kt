package com.deenhustle.app.track

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.core.track.StreakCalculator
import com.deenhustle.app.core.track.StreakSummary
import com.deenhustle.app.core.track.TrackerCsv
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import com.deenhustle.app.data.track.TrackerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject
import kotlin.time.Clock

data class YearMonth(val year: Int, val month: Int) {
    val first: LocalDate get() = LocalDate(year, month, 1)
    val days: List<LocalDate> get() = generateSequence(first) { it.plus(DatePeriod(days = 1)) }.takeWhile { it.month.ordinal + 1 == month }.toList()
    fun previous() = if (month == 1) YearMonth(year - 1, 12) else YearMonth(year, month - 1)
    fun next() = if (month == 12) YearMonth(year + 1, 1) else YearMonth(year, month + 1)

    companion object {
        fun of(date: LocalDate) = YearMonth(date.year, date.month.ordinal + 1)
    }
}

data class TrackState(
    val today: LocalDate,
    /** The last 7 days, oldest first, ending today. */
    val week: List<LocalDate>,
    val statuses: Map<Pair<LocalDate, Prayer>, PrayerStatus>,
    val month: YearMonth,
    /** Prayers logged as done (anything but MISSED) per day of [month]. */
    val monthCounts: Map<LocalDate, Int>,
    val streak: StreakSummary,
    val qada: Int,
    val duhaReminder: Boolean,
    val tahajjudReminder: Boolean,
    val nameStyle: NameStyle,
)

@HiltViewModel
class TrackViewModel @Inject constructor(
    private val tracker: TrackerRepository,
    private val alarmSettings: AlarmSettingsStore,
    private val scheduler: AdhanScheduler,
    displaySettings: DisplaySettingsStore,
    private val locationSettings: LocationSettings,
    private val clock: Clock,
) : ViewModel() {

    private val shownMonth = MutableStateFlow<YearMonth?>(null)

    val state: StateFlow<TrackState?> = combine(
        tracker.allLogs, tracker.qada, alarmSettings.settings, displaySettings.settings, combine(shownMonth, locationSettings.location) { m, l -> m to l },
    ) { logs, qada, alarms, display, (month, location) ->
        val today = clock.now().toLocalDateTime(location.timeZone).date
        val ym = month ?: YearMonth.of(today)
        val statuses = logs.associate { (it.date to it.prayer) to it.status }
        TrackState(
            today = today,
            week = (6 downTo 0).map { today.minus(DatePeriod(days = it)) },
            statuses = statuses,
            month = ym,
            monthCounts = logs.filter { it.date.year == ym.year && it.date.month.ordinal + 1 == ym.month && it.status != PrayerStatus.MISSED }
                .groupingBy { it.date }.eachCount(),
            streak = StreakCalculator.summarise(logs, today),
            qada = qada,
            duhaReminder = alarms.duhaReminder,
            tahajjudReminder = alarms.tahajjudReminder,
            nameStyle = display.nameStyle,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun showMonth(month: YearMonth) {
        shownMonth.value = month
    }

    fun adjustQada(delta: Int) {
        viewModelScope.launch { tracker.adjustQada(delta) }
    }

    fun setDuha(enabled: Boolean) = updateSunnah { it.copy(duhaReminder = enabled) }

    fun setTahajjud(enabled: Boolean) = updateSunnah { it.copy(tahajjudReminder = enabled) }

    private fun updateSunnah(transform: (com.deenhustle.app.core.alarm.AlarmSettings) -> com.deenhustle.app.core.alarm.AlarmSettings) {
        viewModelScope.launch {
            alarmSettings.update(transform)
            scheduler.reschedule("sunnah-settings")
        }
    }

    /** All tracker data as CSV, for the share sheet. */
    suspend fun exportCsv(): String = TrackerCsv.format(tracker.snapshot(), tracker.qadaNow())
}
