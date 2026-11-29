package com.deenhustle.app.profiles

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.WifiNetwork
import com.deenhustle.app.core.profiles.ProfileSettings
import com.deenhustle.app.core.profiles.SoundProfile
import com.deenhustle.app.core.profiles.SsidHasher
import com.deenhustle.app.core.profiles.WorkSchedule
import com.deenhustle.app.data.ProfileStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock

/** What the current Wi-Fi is, as far as the app can tell right now. */
enum class WifiStatus { NEEDS_PERMISSION, NOT_ON_WIFI, NAME_HIDDEN, HOME, WORK, UNTAGGED }

/**
 * Reads the Wi-Fi name in the foreground (on app resume) and remembers which profile this
 * connection is, so the adhan can use it later from the background without location (FR-09).
 */
@Singleton
class ProfileRefresher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: ProfileStore,
    private val clock: Clock,
) {
    suspend fun refresh(): WifiStatus {
        val handle = WifiNetwork.activeWifiHandle(context) ?: return WifiStatus.NOT_ON_WIFI
        if (!WifiNetwork.hasLocationPermission(context)) return WifiStatus.NEEDS_PERMISSION
        val ssid = SsidHasher.normalise(WifiNetwork.currentSsid(context))
        if (store.current().enabled) store.observe(ssid, handle, clock.now().toEpochMilliseconds())
        if (ssid == null) return WifiStatus.NAME_HIDDEN
        val s = store.current()
        return when (s.profileForHash(SsidHasher.hash(s.salt.ifEmpty { return WifiStatus.UNTAGGED }, ssid))) {
            SoundProfile.HOME -> WifiStatus.HOME
            SoundProfile.WORK -> WifiStatus.WORK
            SoundProfile.UNKNOWN -> WifiStatus.UNTAGGED
        }
    }

    /** Tags the current Wi-Fi. Returns false if the name can't be read right now. */
    suspend fun tagCurrent(profile: SoundProfile): Boolean {
        val handle = WifiNetwork.activeWifiHandle(context) ?: return false
        val ssid = SsidHasher.normalise(WifiNetwork.currentSsid(context)) ?: return false
        store.tag(ssid, profile, handle, clock.now().toEpochMilliseconds())
        return true
    }
}

@HiltViewModel
class ProfilesViewModel @Inject constructor(
    private val store: ProfileStore,
    private val refresher: ProfileRefresher,
) : ViewModel() {

    val settings: StateFlow<ProfileSettings> = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileSettings())

    private val _wifi = MutableStateFlow(WifiStatus.NOT_ON_WIFI)
    val wifi: StateFlow<WifiStatus> = _wifi.asStateFlow()

    fun refresh() {
        viewModelScope.launch { _wifi.value = refresher.refresh() }
    }

    fun setEnabled(on: Boolean) {
        viewModelScope.launch {
            store.update { it.copy(enabled = on) }
            _wifi.value = refresher.refresh()
        }
    }

    fun tag(profile: SoundProfile) {
        viewModelScope.launch {
            refresher.tagCurrent(profile)
            _wifi.value = refresher.refresh()
        }
    }

    fun forget() {
        viewModelScope.launch {
            store.forgetNetworks()
            _wifi.value = refresher.refresh()
        }
    }

    fun updateSchedule(transform: (WorkSchedule) -> WorkSchedule) {
        viewModelScope.launch { store.update { it.copy(schedule = transform(it.schedule)) } }
    }
}
