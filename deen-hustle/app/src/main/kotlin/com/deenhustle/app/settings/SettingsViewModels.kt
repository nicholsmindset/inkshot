package com.deenhustle.app.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.alarms.PrayerWindowNotifier
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.alarm.AlarmSettings
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.data.DisplaySettings
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmsViewModel @Inject constructor(
    private val store: AlarmSettingsStore,
    private val scheduler: AdhanScheduler,
    display: DisplaySettingsStore,
) : ViewModel() {
    val settings: StateFlow<AlarmSettings> = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlarmSettings())
    val display: StateFlow<DisplaySettings> = display.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DisplaySettings())

    fun setEnabled(prayer: Prayer, enabled: Boolean) {
        viewModelScope.launch {
            store.update { it.with(prayer, it[prayer].copy(enabled = enabled)) }
            scheduler.reschedule("settings-changed")
        }
    }

    fun setMode(prayer: Prayer, mode: AlertMode) {
        viewModelScope.launch { store.update { it.with(prayer, it[prayer].copy(mode = mode)) } }
    }
}

@HiltViewModel
class MoreViewModel @Inject constructor(
    private val display: DisplaySettingsStore,
    private val windowNotifier: PrayerWindowNotifier,
    give: com.deenhustle.app.data.GiveRepository,
) : ViewModel() {
    /** v2 Prompt 15: the partner Give link (hidden while empty). */
    val giveLink: com.deenhustle.app.core.give.GiveLink = give.content.hastras

    val settings: StateFlow<DisplaySettings> = display.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DisplaySettings())

    fun setNameStyle(style: NameStyle) {
        viewModelScope.launch {
            display.setNameStyle(style)
            windowNotifier.refresh()
        }
    }

    fun setOngoing(enabled: Boolean) {
        viewModelScope.launch {
            display.setOngoingWindowNotification(enabled)
            windowNotifier.refresh()
        }
    }
}
