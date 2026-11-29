package com.deenhustle.app

import android.app.Application
import android.os.UserManager
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.deenhustle.app.alarms.AdhanScheduler
import com.deenhustle.app.alarms.AlarmChannels
import com.deenhustle.app.alarms.AlarmWork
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

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        AlarmChannels.ensure(this)
        // The process can start before first unlock (direct boot): WorkManager needs credential storage.
        if (getSystemService(UserManager::class.java).isUserUnlocked) AlarmWork.ensurePeriodic(this)
        appScope.launch {
            try {
                scheduler.reschedule("app-start")
            } catch (e: Exception) {
                Log.e("DeenHustleApp", "Initial reschedule failed", e)
            }
        }
    }
}
