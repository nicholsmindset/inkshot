package com.deenhustle.app.fajrrise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.core.fajrrise.DismissMission
import com.deenhustle.app.core.fajrrise.FajrRiseQr
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Instant

@HiltViewModel
class FajrRiseViewModel @Inject constructor(
    private val store: AlarmSettingsStore,
    private val scheduler: AdhanScheduler,
) : ViewModel() {

    val settings: StateFlow<FajrRiseSettings> = store.settings.map { it.fajrRise }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FajrRiseSettings())

    private val _testAt = MutableStateFlow<Instant?>(null)
    val testAt: StateFlow<Instant?> = _testAt.asStateFlow()

    fun update(transform: (FajrRiseSettings) -> FajrRiseSettings) {
        viewModelScope.launch {
            store.update { it.copy(fajrRise = transform(it.fajrRise)) }
            scheduler.reschedule("fajr-rise-settings")
        }
    }

    /** Choosing QR creates this phone's private QR token the first time. */
    fun setMission(mission: DismissMission) = update { s ->
        val token = if (mission == DismissMission.QR) s.qrToken ?: FajrRiseQr.newToken() else s.qrToken
        s.copy(mission = mission, qrToken = token)
    }

    fun test() {
        viewModelScope.launch {
            scheduler.scheduleTestFajrRise()
            _testAt.value = kotlin.time.Clock.System.now()
        }
    }
}
