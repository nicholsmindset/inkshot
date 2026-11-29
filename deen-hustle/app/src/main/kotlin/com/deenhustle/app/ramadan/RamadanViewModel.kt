package com.deenhustle.app.ramadan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.core.ramadan.FastStatus
import com.deenhustle.app.core.ramadan.RamadanCalendar
import com.deenhustle.app.core.ramadan.RamadanDates
import com.deenhustle.app.core.ramadan.RamadanMode
import com.deenhustle.app.core.ramadan.RamadanSettings
import com.deenhustle.app.core.ramadan.RamadanSource
import com.deenhustle.app.data.RamadanRepository
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import com.deenhustle.app.data.track.TrackerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import javax.inject.Inject
import kotlin.time.Clock

data class RamadanScreenState(
    val settings: RamadanSettings = RamadanSettings(),
    /** The Ramadan containing today, or the next one, and who decided its dates. */
    val dates: RamadanDates? = null,
    val source: RamadanSource? = null,
    /** Umm al-Qura's first day — where the "set announced dates" picker starts. */
    val suggestedStart: LocalDate? = null,
    val fasted: Int = 0,
    val notFasted: Int = 0,
    val makeup: Int = 0,
    val imsakMinutes: Int = 10,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RamadanViewModel @Inject constructor(
    private val store: AlarmSettingsStore,
    private val scheduler: AdhanScheduler,
    private val repo: RamadanRepository,
    private val tracker: TrackerRepository,
    private val clock: Clock,
) : ViewModel() {

    private fun today() = clock.todayIn(TimeZone.of("Asia/Singapore"))

    val state: StateFlow<RamadanScreenState> = store.settings.map { it.ramadan }.flatMapLatest { s ->
        val today = today()
        val resolved = RamadanCalendar.currentOrNext(today, s, repo.content)
        val dates = resolved?.first
        val fasts = if (dates != null) tracker.fastsBetween(dates.firstDay, dates.lastDay) else tracker.fastsBetween(today, today)
        combine(fasts, tracker.fastMakeup) { f, makeup ->
            RamadanScreenState(
                settings = s,
                dates = dates,
                source = resolved?.second,
                suggestedStart = RamadanCalendar.ummAlQuraStart(today),
                fasted = f.values.count { it == FastStatus.FASTED },
                notFasted = f.values.count { it == FastStatus.NOT_FASTED },
                makeup = makeup,
                imsakMinutes = repo.content.imsakMinutesBeforeSubuh,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RamadanScreenState())

    /** Every change reschedules: Tarawih reminders depend on the mode-independent Ramadan days. */
    private fun update(transform: (RamadanSettings) -> RamadanSettings) {
        viewModelScope.launch {
            store.update { it.copy(ramadan = transform(it.ramadan)) }
            scheduler.reschedule("ramadan-settings")
        }
    }

    fun setMode(mode: RamadanMode) = update { it.copy(mode = mode) }
    fun setTarawih(enabled: Boolean) = update { it.copy(tarawihReminder = enabled) }
    fun setTarawihMinutes(minutes: Int) = update { it.copy(tarawihMinutesAfterIsha = minutes.coerceIn(0, 90)) }
    fun setDates(dates: RamadanDates?) = update { it.copy(userDates = dates) }

    fun adjustMakeup(delta: Int) {
        viewModelScope.launch { tracker.adjustFastMakeup(delta) }
    }
}
