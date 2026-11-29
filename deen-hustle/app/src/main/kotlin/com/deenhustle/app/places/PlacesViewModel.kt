package com.deenhustle.app.places

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.places.PlaceFinder
import com.deenhustle.app.core.places.PlaceHit
import com.deenhustle.app.core.places.PlaceKind
import com.deenhustle.app.data.PlacesRepository
import com.deenhustle.app.onboarding.OneTimeLocation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LocateState { IDLE, LOCATING, FAILED }

data class PlacesUi(
    val query: String = "",
    val kinds: Set<PlaceKind> = emptySet(),
    val from: GeoPoint? = null,
    val locate: LocateState = LocateState.IDLE,
    val hits: List<PlaceHit> = emptyList(),
    /** How many places the app knows in total (to tell "no matches" from "no places yet"). */
    val total: Int = 0,
    val submitEmail: String = "",
)

@HiltViewModel
class PlacesViewModel @Inject constructor(
    private val app: Application,
    private val repo: PlacesRepository,
) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(PlacesUi())
    val state: StateFlow<PlacesUi> = _state.asStateFlow()

    init { recompute() }

    private fun recompute() = _state.update { s ->
        val c = repo.content
        s.copy(hits = PlaceFinder.search(c.places, s.from, s.query, s.kinds), total = c.places.size, submitEmail = c.submitEmail)
    }

    fun setQuery(q: String) { _state.update { it.copy(query = q) }; recompute() }

    fun toggleKind(k: PlaceKind) {
        _state.update { s -> s.copy(kinds = if (k in s.kinds) s.kinds - k else s.kinds + k) }
        recompute()
    }

    /** One location fix, on request, used only to sort the list; never stored or sent. */
    fun locate() {
        viewModelScope.launch {
            _state.update { it.copy(locate = LocateState.LOCATING) }
            val p = OneTimeLocation.get(app)
            _state.update { it.copy(from = p ?: it.from, locate = if (p == null) LocateState.FAILED else LocateState.IDLE) }
            recompute()
        }
    }
}
