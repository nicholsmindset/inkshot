package com.deenhustle.app.alarms

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.deenhustle.app.core.PrayerClock
import com.deenhustle.app.core.displayName
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock

/**
 * Optional ongoing, low-priority notification showing the current prayer window (FR-03 setting).
 * Uses the Silent channel; Android's countdown chronometer keeps it current between boundaries, and
 * one inexact alarm at each boundary (any of the six times) refreshes it — no polling.
 */
@Singleton
class PrayerWindowNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val prayerTimes: PrayerTimesRepository,
    private val locationSettings: LocationSettings,
    private val displaySettings: DisplaySettingsStore,
    private val clock: Clock,
) {
    suspend fun refresh() {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val display = displaySettings.current()
        if (!display.ongoingWindowNotification) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            alarmManager.cancel(refreshIntent(context))
            return
        }
        val location = locationSettings.current()
        val now = clock.now()
        val today = now.toLocalDateTime(location.timeZone).date
        val y = prayerTimes.getDay(today.minus(DatePeriod(days = 1)), location)
        val t = prayerTimes.getDay(today, location)
        val n = prayerTimes.getDay(today.plus(DatePeriod(days = 1)), location)
        val moment = PrayerClock.moment(now, y, t, n)
        val style = display.nameStyle
        val nextName = moment.nextPrayer.displayName(style)
        val nextTime = AlarmNotifier.clock(moment.nextAt, location.timeZone)

        val (title, countdownTo) = moment.current?.let {
            context.getString(R.string.window_until, it.prayer.displayName(style), AlarmNotifier.clock(it.end, location.timeZone)) to it.end
        } ?: (context.getString(R.string.window_between) to moment.nextAt)

        val notification = NotificationCompat.Builder(context, AlarmChannels.SILENT)
            .setSmallIcon(R.drawable.ic_stat_adhan)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.window_next, nextName, nextTime))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setShowWhen(true)
            .setWhen(countdownTo.toEpochMilliseconds())
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setContentIntent(AlarmIntents.showToday(context))
            .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
        // Inexact is fine for a low-priority status line.
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            PrayerClock.nextBoundary(now, t, n).toEpochMilliseconds() + 1_000,
            refreshIntent(context),
        )
    }

    companion object {
        const val NOTIFICATION_ID = 44
        internal const val ACTION_REFRESH = "com.deenhustle.app.alarms.action.REFRESH_WINDOW"

        internal fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 2,
            Intent(context, WindowRefreshReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

@AndroidEntryPoint
class WindowRefreshReceiver : BroadcastReceiver() {
    @Inject lateinit var notifier: PrayerWindowNotifier

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PrayerWindowNotifier.ACTION_REFRESH) return
        val pending = goAsync()
        scope.launch {
            try {
                notifier.refresh()
            } catch (e: Exception) {
                Log.e("WindowRefreshReceiver", "Refresh failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
