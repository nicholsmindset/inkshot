package com.deenhustle.app.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.OnboardingStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import javax.inject.Inject

enum class LocateState { IDLE, LOCATING, FAILED }

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val locationSettings: LocationSettings,
    private val onboardingStore: OnboardingStore,
    private val scheduler: AdhanScheduler,
) : ViewModel() {

    /** null until loaded — the app waits before choosing onboarding vs home. */
    val completed: StateFlow<Boolean?> = onboardingStore.completed
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val location: StateFlow<PrayerLocation> = locationSettings.location
        .stateIn(viewModelScope, SharingStarted.Eagerly, PrayerLocation.Singapore)

    private val _locate = MutableStateFlow(LocateState.IDLE)
    val locate: StateFlow<LocateState> = _locate.asStateFlow()

    fun useSingapore() {
        viewModelScope.launch {
            locationSettings.setSingapore()
            scheduler.reschedule("location-changed")
        }
    }

    /** Called after the permission dialog; [fetch] performs the one-time fix. */
    fun useOneTimeFix(fetch: suspend () -> GeoPoint?) {
        viewModelScope.launch {
            _locate.value = LocateState.LOCATING
            val point = fetch()
            if (point == null) {
                _locate.value = LocateState.FAILED
                return@launch
            }
            locationSettings.setFromFix(point, TimeZone.currentSystemDefault())
            scheduler.reschedule("location-changed")
            _locate.value = LocateState.IDLE
        }
    }

    fun locationDenied() {
        _locate.value = LocateState.FAILED
    }

    fun finish() {
        viewModelScope.launch {
            onboardingStore.markCompleted()
            scheduler.reschedule("onboarding-done")
        }
    }
}
