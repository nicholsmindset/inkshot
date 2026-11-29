package com.deenhustle.app.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.calendar.BlockTitle
import com.deenhustle.app.core.calendar.CalendarGuardSettings
import com.deenhustle.app.data.CalendarGuardStore
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.plus.PlusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class GuardUi(
    val settings: CalendarGuardSettings = CalendarGuardSettings(),
    val plusActive: Boolean = false,
    val hasPermission: Boolean = false,
    val calendars: List<PhoneCalendar> = emptyList(),
    val outcome: GuardOutcome? = null,
    val nameStyle: NameStyle = NameStyle.MALAY,
)

@HiltViewModel
class CalendarGuardViewModel @Inject constructor(
    private val store: CalendarGuardStore,
    private val sync: CalendarGuardSync,
    private val calendar: DeviceCalendar,
    private val plus: PlusRepository,
    private val display: DisplaySettingsStore,
) : ViewModel() {
    private val _state = MutableStateFlow(GuardUi())
    val state: StateFlow<GuardUi> = _state.asStateFlow()

    init {
        viewModelScope.launch { plus.active.collect { a -> _state.update { it.copy(plusActive = a) } } }
        viewModelScope.launch { display.settings.collect { d -> _state.update { it.copy(nameStyle = d.nameStyle) } } }
        refresh()
    }

    /** Re-read calendars and re-sync; also called after the permission dialog. */
    fun refresh() {
        viewModelScope.launch {
            val (perm, cals) = withContext(Dispatchers.IO) { calendar.hasPermission() to calendar.writableCalendars() }
            val outcome = sync.sync()
            _state.update { it.copy(settings = store.current(), hasPermission = perm, calendars = cals, outcome = outcome) }
        }
    }

    private fun change(transform: (CalendarGuardSettings) -> CalendarGuardSettings) {
        viewModelScope.launch {
            store.update(transform)
            _state.update { it.copy(settings = store.current()) }
            refresh()
        }
    }

    fun setEnabled(enabled: Boolean) = change { it.copy(enabled = enabled) }
    fun pickCalendar(id: Long) = change { it.copy(calendarId = id) }
    fun togglePrayer(p: Prayer) = change { s ->
        val next = if (p in s.prayers) s.prayers - p else s.prayers + p
        if (next.isEmpty()) s else s.copy(prayers = next) // keep at least one
    }
    fun setMinutes(m: Int) = change { it.copy(blockMinutes = m.coerceIn(CalendarGuardSettings.BLOCK_RANGE)) }
    fun setWeekdaysOnly(on: Boolean) = change { it.copy(weekdaysOnly = on) }
    fun setTitle(t: BlockTitle) = change { it.copy(title = t) }

    /** Turn off and remove every future block this app added. */
    fun removeAll() = setEnabled(false)

}
