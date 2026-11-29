package com.deenhustle.app.alarmtest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.data.alarm.AlarmLogDao
import com.deenhustle.app.data.alarm.AlarmLogEntry
import com.deenhustle.app.data.alarm.ScheduledAlarmDao
import com.deenhustle.app.data.alarm.ScheduledAlarmEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * TEMPORARY (Prompt 3 gate): drives the alarm test panel. Replaced by Alarm Health (Prompt 4, FR-07).
 */
@HiltViewModel
class AlarmTestViewModel @Inject constructor(
    private val scheduler: AdhanScheduler,
    scheduledDao: ScheduledAlarmDao,
    logDao: AlarmLogDao,
) : ViewModel() {

    val upcomingAdhans: StateFlow<List<ScheduledAlarmEntity>> = scheduledDao.observe()
        .map { rows -> rows.filter { it.kind == AlarmKind.ADHAN.name }.take(6) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lastFired: StateFlow<AlarmLogEntry?> = logDao.lastFired()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun canScheduleExactAlarms(): Boolean = scheduler.canScheduleExactAlarms()

    fun testAdhan() {
        viewModelScope.launch { scheduler.scheduleTestAdhan() }
    }

    fun reschedule() {
        viewModelScope.launch { scheduler.reschedule("manual") }
    }
}
