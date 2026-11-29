package com.deenhustle.app.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.alarms.AlarmHealth
import com.deenhustle.app.alarms.AlarmHealthChecker
import com.deenhustle.app.alarms.HealthDetail
import com.deenhustle.app.alarms.HealthItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Instant

/** Activity-scoped: refreshed on every app resume (FR-07) and shared by Home, Health and onboarding. */
@HiltViewModel
class HealthViewModel @Inject constructor(
    private val checker: AlarmHealthChecker,
    private val scheduler: AdhanScheduler,
) : ViewModel() {

    private val _health = MutableStateFlow<AlarmHealth?>(null)
    val health: StateFlow<AlarmHealth?> = _health.asStateFlow()

    private val _testScheduledAt = MutableStateFlow<Instant?>(null)
    val testScheduledAt: StateFlow<Instant?> = _testScheduledAt.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            var h = checker.check()
            // A permission was just granted in Settings: upgrade inexact/missing alarms right away.
            val scheduleDetail = h[HealthItem.SCHEDULE].detail
            if (scheduler.canScheduleExactAlarms() && scheduleDetail in setOf(HealthDetail.INEXACT, HealthDetail.NOTHING_SCHEDULED, HealthDetail.SYSTEM_HAS_NO_ALARM)) {
                scheduler.reschedule("health-resume")
                h = checker.check()
            }
            _health.value = h
        }
    }

    fun testAdhan() {
        viewModelScope.launch {
            _testScheduledAt.value = scheduler.scheduleTestAdhan()
            _health.value = checker.check()
        }
    }
}
