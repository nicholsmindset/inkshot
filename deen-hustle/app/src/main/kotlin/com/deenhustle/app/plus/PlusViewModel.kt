package com.deenhustle.app.plus

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.core.plus.PlusKind
import com.deenhustle.app.core.plus.PlusOption
import com.deenhustle.app.core.plus.SupporterPrompts
import com.deenhustle.app.data.PlusStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Clock

enum class PlusMessage { RESTORED, NOTHING_TO_RESTORE, PLAY_UNAVAILABLE, LAUNCH_FAILED }

data class PlusUi(
    val active: Boolean = false,
    val kind: PlusKind? = null,
    val offers: List<PlusOffer> = emptyList(),
    val loading: Boolean = true,
    val message: PlusMessage? = null,
    /** Debug build: Plus unlocked for testing. */
    val testUnlock: Boolean = false,
)

@HiltViewModel
class PlusViewModel @Inject constructor(
    private val repo: PlusRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(PlusUi(testUnlock = repo.testUnlock))
    val state: StateFlow<PlusUi> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repo.entitlement.collect { e -> _state.update { it.copy(active = e.isActive(clock.now()), kind = e.kind) } }
        }
        viewModelScope.launch {
            repo.refresh()
            val offers = repo.offers()
            _state.update { it.copy(offers = offers, loading = false) }
        }
    }

    fun buy(activity: Activity, option: PlusOption) {
        viewModelScope.launch {
            if (!repo.buy(activity, option)) _state.update { it.copy(message = PlusMessage.LAUNCH_FAILED) }
        }
    }

    fun restore() {
        viewModelScope.launch {
            val reached = repo.refresh()
            val active = repo.entitlement.first().isActive(clock.now())
            _state.update {
                it.copy(message = when {
                    !reached -> PlusMessage.PLAY_UNAVAILABLE
                    active -> PlusMessage.RESTORED
                    else -> PlusMessage.NOTHING_TO_RESTORE
                })
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
}

/**
 * The supporter card on Today. Decided once per app session: if the rules allow it, the showing is
 * recorded straight away and the card stays until dismissed (so it can't flash or repeat).
 */
@HiltViewModel
class SupporterViewModel @Inject constructor(
    private val store: PlusStore,
    private val repo: PlusRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    init {
        viewModelScope.launch {
            val now = clock.now()
            val state = store.prompts.first()
            if (SupporterPrompts.shouldShow(state, repo.active.first(), now)) {
                store.updatePrompts { SupporterPrompts.recordShown(it, now) }
                _visible.value = true
            }
        }
    }

    fun dismiss() { _visible.value = false }

    fun optOut() {
        _visible.value = false
        viewModelScope.launch { store.updatePrompts { it.copy(optedOut = true) } }
    }
}
