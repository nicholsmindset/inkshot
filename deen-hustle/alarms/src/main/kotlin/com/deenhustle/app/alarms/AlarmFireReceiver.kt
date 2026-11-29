package com.deenhustle.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.displayName
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.alarm.AlarmEvent
import com.deenhustle.app.data.alarm.AlarmLogDao
import com.deenhustle.app.data.alarm.AlarmLogEntry
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Receives every adhan / reminder / iqamah / test alarm. Direct-boot aware. */
@AndroidEntryPoint
class AlarmFireReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: AdhanScheduler
    @Inject lateinit var settingsStore: AlarmSettingsStore
    @Inject lateinit var locationSettings: LocationSettings
    @Inject lateinit var displaySettings: DisplaySettingsStore
    @Inject lateinit var logDao: AlarmLogDao
    @Inject lateinit var clock: Clock

    override fun onReceive(context: Context, intent: Intent) {
        val fired = AlarmIntents.parse(intent) ?: return
        val pending = goAsync()
        scope.launch {
            try {
                handle(context.applicationContext, fired)
            } catch (e: Exception) {
                Log.e(TAG, "Alarm handling failed", e)
                log(fired, AlarmEvent.ERROR, e.toString())
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(context: Context, fired: FiredAlarm) {
        val settings = settingsStore.current()
        val zone = locationSettings.current().timeZone
        val name = fired.prayer.displayName(displaySettings.current().nameStyle)
        val late = clock.now() - fired.triggerAt
        val code = fired.requestCode

        if (late > STALE_AFTER) {
            // Phone was off/asleep through it: don't sound an adhan long after the time.
            if (fired.kind == AlarmKind.ADHAN) AlarmNotifier.postLate(context, name, fired.prayerTime, zone, code)
            log(fired, AlarmEvent.SKIPPED_STALE, "late=${late.inWholeSeconds}s")
        } else {
            when (fired.kind) {
                null, AlarmKind.ADHAN -> {
                    val mode = if (fired.isTest) AlertMode.SOUND else settings[fired.prayer].mode
                    val request = AdhanRequest(fired.prayer, name, fired.prayerTime, mode, settings.soundIdFor(fired.prayer), fired.isTest, zone)
                    val path = startAdhan(context, request, code)
                    log(fired, AlarmEvent.FIRED, "mode=$mode path=$path late=${late.inWholeSeconds}s")
                }
                AlarmKind.REMINDER -> {
                    AlarmNotifier.postReminder(context, name, fired.prayerTime, zone, (fired.prayerTime - fired.triggerAt).inWholeMinutes, code)
                    log(fired, AlarmEvent.FIRED, null)
                }
                AlarmKind.IQAMAH -> {
                    AlarmNotifier.postIqamah(context, name, code)
                    log(fired, AlarmEvent.FIRED, null)
                }
                AlarmKind.DUHA -> {
                    AlarmNotifier.postDuha(context, fired.prayerTime, zone, code)
                    log(fired, AlarmEvent.FIRED, null)
                }
                AlarmKind.TAHAJJUD -> {
                    AlarmNotifier.postTahajjud(context, name, fired.prayerTime, zone, code)
                    log(fired, AlarmEvent.FIRED, null)
                }
            }
        }
        if (!fired.isTest) scheduler.reschedule("after-fire") // keep the rolling window topped up
    }

    /** Returns which path played it, for the log. */
    private fun startAdhan(context: Context, request: AdhanRequest, code: Int): String {
        if (request.mode == AlertMode.SILENT) {
            AlarmNotifier.postSilentAdhan(context, request, code)
            return "silent-notification"
        }
        return try {
            AdhanPlaybackService.start(context, request)
            "service"
        } catch (e: IllegalStateException) {
            // e.g. ForegroundServiceStartNotAllowedException: the channel plays the adhan instead.
            Log.w(TAG, "Foreground service refused; using notification fallback", e)
            AlarmNotifier.postFallbackAdhan(context, request, code)
            "channel-fallback"
        }
    }

    private suspend fun log(fired: FiredAlarm, event: AlarmEvent, detail: String?) {
        logDao.insert(
            listOf(
                AlarmLogEntry(
                    event = event,
                    kind = fired.kind?.name ?: AdhanScheduler.KIND_TEST,
                    prayer = fired.prayer.name,
                    date = fired.date.toString(),
                    triggerAtMillis = fired.triggerAt.toEpochMilliseconds(),
                    loggedAtMillis = clock.now().toEpochMilliseconds(),
                    detail = detail,
                ),
            ),
        )
    }

    private companion object {
        const val TAG = "AlarmFireReceiver"
        val STALE_AFTER = 10.minutes
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
