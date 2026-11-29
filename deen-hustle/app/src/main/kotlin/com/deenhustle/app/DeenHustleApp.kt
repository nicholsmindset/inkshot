package com.deenhustle.app

import android.app.Application
import android.os.UserManager
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.alarms.AlarmChannels
import com.deenhustle.app.alarms.AlarmWork
import com.deenhustle.app.alarms.PrayerWindowNotifier
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.track.TrackerRepository
import com.deenhustle.app.widget.WidgetUpdates
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class DeenHustleApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var scheduler: AdhanScheduler
    @Inject lateinit var windowNotifier: PrayerWindowNotifier
    @Inject lateinit var tracker: TrackerRepository
    @Inject lateinit var displaySettings: DisplaySettingsStore
    @Inject lateinit var locationSettings: LocationSettings
    @Inject lateinit var plus: com.deenhustle.app.plus.PlusRepository
    @Inject lateinit var plusStore: com.deenhustle.app.data.PlusStore
    @Inject lateinit var calendarGuard: com.deenhustle.app.calendar.CalendarGuardSync

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        AlarmChannels.ensure(this)
        // The process can start before first unlock (direct boot): WorkManager needs credential storage.
        if (getSystemService(UserManager::class.java).isUserUnlocked) {
            AlarmWork.ensurePeriodic(this)
            com.deenhustle.app.calendar.CalendarGuardSync.ensurePeriodic(this)
            // Deen Hustle Plus (v2 Prompt 12): ask Play once per start, and again after any purchase.
            appScope.launch {
                runCatching { plusStore.markFirstSeen() }
                runCatching { plus.refresh() }
                // Calendar guard (v2 Prompt 13): top up the 7-day window now and twice a day.
                runCatching { calendarGuard.sync() }
                plus.purchaseUpdates.collect { runCatching { plus.refresh(); calendarGuard.sync() } }
            }
            // Widgets follow the tracker and settings (FR-12). Credential storage: unlocked only.
            appScope.launch {
                combine(tracker.allLogs, displaySettings.settings, locationSettings.location) { _, _, _ -> }
                    .collectLatest {
                        delay(300)
                        runCatching { WidgetUpdates.refreshAll(this@DeenHustleApp) }
                    }
            }
        }
        appScope.launch {
            try {
                scheduler.reschedule("app-start")
                windowNotifier.refresh()
            } catch (e: Exception) {
                Log.e("DeenHustleApp", "Initial reschedule failed", e)
            }
        }
    }
}
