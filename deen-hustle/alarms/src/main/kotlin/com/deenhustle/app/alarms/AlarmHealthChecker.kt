package com.deenhustle.app.alarms

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.alarm.AlarmLogDao
import com.deenhustle.app.data.alarm.AlarmLogEntry
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import com.deenhustle.app.data.alarm.ScheduledAlarmDao
import com.deenhustle.app.data.alarm.ScheduledAlarmEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.datetime.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Instant

/** One row on the Alarm Health screen (FR-07). */
enum class HealthItem { NOTIFICATIONS, EXACT_ALARMS, FULL_SCREEN, BATTERY_OPTIMIZATION, DND_ACCESS, SCHEDULE, LAST_ADHAN }

enum class HealthStatus {
    /** Green. */
    OK,
    /** Red: adhans may not fire or may be late. Shown in the Today banner. */
    NEEDS_FIX,
    /** Not required; off. */
    OPTIONAL,
    /** Informational, no action. */
    INFO,
}

data class HealthRow(val item: HealthItem, val status: HealthStatus, val detail: HealthDetail? = null)

enum class HealthDetail { CHANNEL_BLOCKED, NOTHING_SCHEDULED, INEXACT, SYSTEM_HAS_NO_ALARM, NONE_YET }

data class AlarmHealth(
    val rows: List<HealthRow>,
    /** Our scheduled adhans for the next 7 days. */
    val upcomingAdhans: List<ScheduledAlarmEntity>,
    /** AlarmManager.nextAlarmClock — what the system will actually ring next. */
    val systemNextAlarm: Instant?,
    val systemNextAlarmIsOurs: Boolean,
    val lastAdhan: AlarmLogEntry?,
    /** Zone the prayer times are shown in (Asia/Singapore unless the user is elsewhere). */
    val timeZone: TimeZone,
) {
    val needsAttention: Boolean get() = rows.any { it.status == HealthStatus.NEEDS_FIX }
    operator fun get(item: HealthItem): HealthRow = rows.first { it.item == item }
}

/** Reads the live system state behind every Alarm Health row. Cheap; called on every app resume. */
@Singleton
class AlarmHealthChecker @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val scheduler: AdhanScheduler,
    private val scheduledDao: ScheduledAlarmDao,
    private val logDao: AlarmLogDao,
    private val settingsStore: AlarmSettingsStore,
    private val locationSettings: LocationSettings,
) {
    suspend fun check(): AlarmHealth {
        val nm = context.getSystemService(NotificationManager::class.java)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val power = context.getSystemService(PowerManager::class.java)
        val settings = settingsStore.current()

        val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val usedChannels = setOf(settings.adhanSoundId, settings.fajrAdhanSoundId).map { AlarmChannels.adhanChannelId(AdhanSounds.byId(it).id) }
        val channelBlocked = usedChannels.any { nm.getNotificationChannel(it)?.importance == NotificationManager.IMPORTANCE_NONE }
        val notifications = when {
            !notificationsOn -> HealthRow(HealthItem.NOTIFICATIONS, HealthStatus.NEEDS_FIX)
            channelBlocked -> HealthRow(HealthItem.NOTIFICATIONS, HealthStatus.NEEDS_FIX, HealthDetail.CHANNEL_BLOCKED)
            else -> HealthRow(HealthItem.NOTIFICATIONS, HealthStatus.OK)
        }

        val exact = scheduler.canScheduleExactAlarms()
        val fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || nm.canUseFullScreenIntent()
        val battery = power.isIgnoringBatteryOptimizations(context.packageName)
        val dnd = nm.isNotificationPolicyAccessGranted

        val upcoming = scheduledDao.all().filter { it.kind == AlarmKind.ADHAN.name }
        val systemNext = alarmManager.nextAlarmClock
        val systemNextIsOurs = systemNext?.showIntent?.creatorPackage == context.packageName
        val schedule = when {
            upcoming.isEmpty() -> HealthRow(HealthItem.SCHEDULE, HealthStatus.NEEDS_FIX, HealthDetail.NOTHING_SCHEDULED)
            upcoming.any { !it.exact } -> HealthRow(HealthItem.SCHEDULE, HealthStatus.NEEDS_FIX, HealthDetail.INEXACT)
            systemNext == null -> HealthRow(HealthItem.SCHEDULE, HealthStatus.NEEDS_FIX, HealthDetail.SYSTEM_HAS_NO_ALARM)
            else -> HealthRow(HealthItem.SCHEDULE, HealthStatus.OK)
        }
        val lastAdhan = logDao.lastFiredAdhan()

        return AlarmHealth(
            rows = listOf(
                notifications,
                HealthRow(HealthItem.EXACT_ALARMS, if (exact) HealthStatus.OK else HealthStatus.NEEDS_FIX),
                HealthRow(HealthItem.FULL_SCREEN, if (fullScreen) HealthStatus.OK else HealthStatus.NEEDS_FIX),
                HealthRow(HealthItem.BATTERY_OPTIMIZATION, if (battery) HealthStatus.OK else HealthStatus.NEEDS_FIX),
                HealthRow(HealthItem.DND_ACCESS, if (dnd) HealthStatus.OK else HealthStatus.OPTIONAL),
                schedule,
                HealthRow(HealthItem.LAST_ADHAN, HealthStatus.INFO, if (lastAdhan == null) HealthDetail.NONE_YET else null),
            ),
            upcomingAdhans = upcoming,
            systemNextAlarm = systemNext?.let { Instant.fromEpochMilliseconds(it.triggerTime) },
            systemNextAlarmIsOurs = systemNextIsOurs,
            lastAdhan = lastAdhan,
            timeZone = locationSettings.current().timeZone,
        )
    }
}
