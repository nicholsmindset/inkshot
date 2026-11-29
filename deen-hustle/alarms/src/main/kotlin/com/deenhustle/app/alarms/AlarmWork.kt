package com.deenhustle.app.alarms

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/** Every 6 h: verify and reschedule (CLAUDE.md #2) — catches OEMs that silently drop alarms. */
@HiltWorker
class AlarmVerifyWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scheduler: AdhanScheduler,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        scheduler.reschedule("periodic-6h")
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}

object AlarmWork {
    private const val UNIQUE_NAME = "adhan-verify-6h"

    /** Safe to call repeatedly; KEEP leaves an existing schedule alone. Requires an unlocked user. */
    fun ensurePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<AlarmVerifyWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
