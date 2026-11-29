package com.deenhustle.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Reschedules on every event that can drop or invalidate alarms (CLAUDE.md #2): boot (including
 * locked boot, before first unlock), clock or time-zone change, app update, and the exact-alarm
 * permission being granted. Direct-boot aware; storage it touches is device-protected.
 */
@AndroidEntryPoint
class RescheduleReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: AdhanScheduler
    @Inject lateinit var windowNotifier: PrayerWindowNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED) return
        val pending = goAsync()
        scope.launch {
            try {
                scheduler.reschedule(action.substringAfterLast('.'))
                windowNotifier.refresh()
                // WorkManager uses credential-protected storage: only touch it once unlocked.
                if (context.getSystemService(UserManager::class.java).isUserUnlocked) AlarmWork.ensurePeriodic(context)
            } catch (e: Exception) {
                Log.e("RescheduleReceiver", "Reschedule failed for $action", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED, // android.intent.action.TIME_SET
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (API 31+); never sent below 31.
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
