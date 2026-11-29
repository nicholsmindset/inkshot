package com.deenhustle.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerClock
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.core.PrayerMoment
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
import com.deenhustle.app.data.track.TrackerRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/** Widgets and the tile aren't Hilt-injectable, so they reach the graph through this entry point. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun prayerTimes(): PrayerTimesRepository
    fun location(): LocationSettings
    fun display(): DisplaySettingsStore
    fun tracker(): TrackerRepository
    fun clock(): Clock
}

fun Context.widgetEntryPoint(): WidgetEntryPoint = EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** Everything a widget or the tile shows, computed once per update. */
data class WidgetSnapshot(
    val now: Instant,
    val zone: TimeZone,
    val date: LocalDate,
    val today: PrayerDay,
    val moment: PrayerMoment,
    val style: NameStyle,
    /** Today's logged statuses (fard only). */
    val logged: Map<Prayer, PrayerStatus>,
    /** What "Prayed" would log right now, or null between Syuruk and Zohor. */
    val loggable: Pair<Prayer, LocalDate>?,
    val loggableDone: Boolean,
    /** When something on a widget next changes: the next prayer time or midnight. */
    val nextRefresh: Instant,
)

object WidgetData {
    suspend fun load(context: Context): WidgetSnapshot {
        val e = context.widgetEntryPoint()
        val location = e.location().current()
        val zone = location.timeZone
        val now = e.clock().now()
        val date = now.toLocalDateTime(zone).date
        val repo = e.prayerTimes()
        val y = repo.getDay(date.minus(DatePeriod(days = 1)), location)
        val t = repo.getDay(date, location)
        val n = repo.getDay(date.plus(DatePeriod(days = 1)), location)
        val moment = PrayerClock.moment(now, y, t, n)
        val loggable = PrayerClock.loggableNow(moment, zone)
        val logs = e.tracker().logsBetween(date.minus(DatePeriod(days = 1)), date).first()
        val logged = logs.filter { it.date == date }.associate { it.prayer to it.status }
        val loggableDone = loggable != null && logs.any { it.date == loggable.second && it.prayer == loggable.first }
        val midnight = date.plus(DatePeriod(days = 1)).atStartOfDayIn(zone)
        return WidgetSnapshot(
            now, zone, date, t, moment, e.display().current().nameStyle, logged, loggable, loggableDone,
            nextRefresh = minOf(PrayerClock.nextBoundary(now, t, n), midnight),
        )
    }
}

/**
 * Keeps both widgets current without polling (FR-12): one alarm at the next prayer boundary or
 * midnight, whichever is first, plus a refresh whenever the user logs a prayer or changes settings.
 */
object WidgetUpdates {
    const val ACTION_REFRESH = "com.deenhustle.app.widget.action.REFRESH"

    suspend fun refreshAll(context: Context) {
        // The tracker lives in credential-protected storage: wait for unlock.
        if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
        NextPrayerWidget().updateAll(context)
        TodayLogWidget().updateAll(context)
        scheduleNext(context, WidgetData.load(context).nextRefresh)
    }

    private fun scheduleNext(context: Context, at: Instant) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = refreshIntent(context)
        val t = at.toEpochMilliseconds() + 1_000
        // A widget showing the wrong next prayer is a small but real bug, so prefer exact.
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC, t, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC, t, pi)
        }
    }

    private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 10,
        Intent(context, WidgetRefreshReceiver::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Boundary alarm, clock/zone changes and app updates → refresh widgets. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        val pending = goAsync()
        scope.launch {
            try {
                WidgetUpdates.refreshAll(context.applicationContext)
            } catch (e: Exception) {
                Log.e("WidgetRefresh", "Widget refresh failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val HANDLED = setOf(
            WidgetUpdates.ACTION_REFRESH,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_BOOT_COMPLETED,
        )
    }
}
