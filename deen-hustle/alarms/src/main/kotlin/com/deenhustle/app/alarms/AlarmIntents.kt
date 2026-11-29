package com.deenhustle.app.alarms

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.core.alarm.PlannedAlarm
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** An alarm as delivered to [AlarmFireReceiver]. `kind == null` means the test adhan. */
data class FiredAlarm(
    val requestCode: Int,
    val kind: AlarmKind?,
    val prayer: Prayer,
    val date: LocalDate,
    val triggerAt: Instant,
    val prayerTime: Instant,
    /** Fajr Rise only: how many times this alarm has already been snoozed. */
    val snoozeCount: Int = 0,
) {
    val isTest: Boolean get() = kind == null
}

internal object AlarmIntents {
    const val ACTION_FIRE = "com.deenhustle.app.alarms.action.FIRE"
    private const val EXTRA_CODE = "code"
    private const val EXTRA_KIND = "kind"
    private const val EXTRA_PRAYER = "prayer"
    private const val EXTRA_DATE = "date"
    private const val EXTRA_TRIGGER = "triggerAt"
    private const val EXTRA_PRAYER_TIME = "prayerTime"
    private const val EXTRA_SNOOZE = "snooze"

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun firePendingIntent(context: Context, alarm: PlannedAlarm): PendingIntent =
        firePendingIntent(context, FiredAlarm(alarm.requestCode, alarm.kind, alarm.prayer, alarm.date, alarm.triggerAt, alarm.prayerTime))

    fun firePendingIntent(context: Context, alarm: FiredAlarm): PendingIntent {
        val intent = baseIntent(context).apply {
            putExtra(EXTRA_CODE, alarm.requestCode)
            putExtra(EXTRA_KIND, alarm.kind?.name)
            putExtra(EXTRA_PRAYER, alarm.prayer.name)
            putExtra(EXTRA_DATE, alarm.date.toString())
            putExtra(EXTRA_TRIGGER, alarm.triggerAt.toEpochMilliseconds())
            putExtra(EXTRA_PRAYER_TIME, alarm.prayerTime.toEpochMilliseconds())
            putExtra(EXTRA_SNOOZE, alarm.snoozeCount)
        }
        return PendingIntent.getBroadcast(context, alarm.requestCode, intent, FLAGS)
    }

    /** Matches the PendingIntent for [requestCode] (extras are not part of PendingIntent identity). */
    fun existingFirePendingIntent(context: Context, requestCode: Int): PendingIntent? =
        PendingIntent.getBroadcast(context, requestCode, baseIntent(context), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

    fun parse(intent: Intent): FiredAlarm? {
        if (intent.action != ACTION_FIRE) return null
        return try {
            FiredAlarm(
                requestCode = intent.getIntExtra(EXTRA_CODE, -1),
                kind = intent.getStringExtra(EXTRA_KIND)?.let(AlarmKind::valueOf),
                prayer = Prayer.valueOf(intent.getStringExtra(EXTRA_PRAYER) ?: return null),
                date = LocalDate.parse(intent.getStringExtra(EXTRA_DATE) ?: return null),
                triggerAt = Instant.fromEpochMilliseconds(intent.getLongExtra(EXTRA_TRIGGER, 0)),
                prayerTime = Instant.fromEpochMilliseconds(intent.getLongExtra(EXTRA_PRAYER_TIME, 0)),
                snoozeCount = intent.getIntExtra(EXTRA_SNOOZE, 0),
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** setAlarmClock's showIntent: opens the app (Today screen) without :alarms depending on :app. */
    fun showToday(context: Context): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setPackage(context.packageName)
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, REQUEST_SHOW_TODAY, launch, FLAGS)
    }

    private fun baseIntent(context: Context) =
        Intent(context, AlarmFireReceiver::class.java).setAction(ACTION_FIRE)

    private const val REQUEST_SHOW_TODAY = 1
}
