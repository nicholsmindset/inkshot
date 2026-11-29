package com.deenhustle.app.alarms

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.alarm.AlertMode
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** What to play for one adhan. */
data class AdhanRequest(
    val prayer: Prayer,
    /** Display name in the user's chosen style (Subuh / Fajr). */
    val name: String,
    val prayerTime: Instant,
    val mode: AlertMode,
    val soundId: String,
    val isTest: Boolean,
    val timeZone: TimeZone,
    /** Work profile (FR-09): with VIBRATE, also play a short chime. */
    val shortChime: Boolean = false,
)

/** Builds and posts every alarm notification. Copy is calm and factual — never guilt (CLAUDE.md). */
internal object AlarmNotifier {
    const val PLAYING_NOTIFICATION_ID = 42

    fun clock(time: Instant, zone: TimeZone): String = time.toLocalDateTime(zone).time.let { "%02d:%02d".format(it.hour, it.minute) }

    /** Fajr (and the test) take over the lock screen, if Android allows full-screen intents. */
    fun wantsFullScreen(request: AdhanRequest) = request.prayer == Prayer.FAJR && request.mode != AlertMode.SILENT

    fun canUseFullScreenIntent(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    /** The ongoing notification while AdhanPlaybackService plays: the service makes the sound. */
    fun buildPlaying(context: Context, request: AdhanRequest): Notification {
        val name = request.name
        val builder = NotificationCompat.Builder(context, AlarmChannels.adhanChannelId(AdhanSounds.byId(request.soundId).id))
            .setSmallIcon(R.drawable.ic_stat_adhan)
            .setContentTitle(context.getString(R.string.adhan_title, name))
            .setContentText(context.getString(R.string.adhan_text, clock(request.prayerTime, request.timeZone)))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true) // the service plays the adhan; the channel sound is the fallback path
            .setContentIntent(AlarmIntents.showToday(context))
            .setDeleteIntent(AdhanPlaybackService.stopPendingIntent(context))
            .addAction(0, context.getString(R.string.action_stop), AdhanPlaybackService.stopPendingIntent(context))
            .addAction(0, context.getString(R.string.action_prayed), PrayedReceiver.pendingIntent(context, request, PLAYING_NOTIFICATION_ID))
        if (wantsFullScreen(request) && canUseFullScreenIntent(context)) {
            builder.setFullScreenIntent(AdhanAlarmActivity.pendingIntent(context, request), true)
        }
        return builder.build()
    }

    /** Used when the playback service cannot start: the channel itself plays the adhan. */
    fun postFallbackAdhan(context: Context, request: AdhanRequest, notificationId: Int) {
        val name = request.name
        val channel = if (request.mode == AlertMode.SOUND) AlarmChannels.adhanChannelId(AdhanSounds.byId(request.soundId).id) else AlarmChannels.SILENT
        post(
            context, notificationId,
            NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_adhan)
                .setContentTitle(context.getString(R.string.adhan_title, name))
                .setContentText(context.getString(R.string.adhan_text, clock(request.prayerTime, request.timeZone)))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(AlarmIntents.showToday(context))
                .setAutoCancel(true)
                .addAction(0, context.getString(R.string.action_prayed), PrayedReceiver.pendingIntent(context, request, notificationId))
                .build(),
        )
    }

    /** SILENT mode: a quiet notification only. */
    fun postSilentAdhan(context: Context, request: AdhanRequest, notificationId: Int) {
        val n = NotificationCompat.Builder(context, AlarmChannels.SILENT)
            .setSmallIcon(R.drawable.ic_stat_adhan)
            .setContentTitle(context.getString(R.string.adhan_title, request.name))
            .setContentText(context.getString(R.string.adhan_text, clock(request.prayerTime, request.timeZone)))
            .setContentIntent(AlarmIntents.showToday(context))
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.action_prayed), PrayedReceiver.pendingIntent(context, request, notificationId))
            .build()
        post(context, notificationId, n)
    }

    /** Optional Sunnah reminders (FR-10). Neutral, factual copy; no hadith or ruling text. */
    fun postDuha(context: Context, endsAt: Instant, zone: TimeZone, notificationId: Int) {
        post(context, notificationId, simple(context, AlarmChannels.REMINDERS, context.getString(R.string.duha_title), context.getString(R.string.duha_text, clock(endsAt, zone))))
    }

    fun postTahajjud(context: Context, fajrName: String, fajrAt: Instant, zone: TimeZone, notificationId: Int) {
        post(context, notificationId, simple(context, AlarmChannels.REMINDERS, context.getString(R.string.tahajjud_title), context.getString(R.string.tahajjud_text, fajrName, clock(fajrAt, zone))))
    }

    /** Ramadan (v2 Prompt 11): a quiet reminder after Isyak. Neutral copy, no ruling text. */
    fun postTarawih(context: Context, notificationId: Int) {
        post(context, notificationId, simple(context, AlarmChannels.REMINDERS, context.getString(R.string.tarawih_title), context.getString(R.string.tarawih_text)))
    }

    fun cancel(context: Context, notificationId: Int) = NotificationManagerCompat.from(context).cancel(notificationId)

    fun postReminder(context: Context, name: String, prayerTime: Instant, zone: TimeZone, minutes: Long, notificationId: Int) {
        post(context, notificationId, simple(context, AlarmChannels.REMINDERS, context.getString(R.string.reminder_title, name, minutes), context.getString(R.string.adhan_text, clock(prayerTime, zone))))
    }

    fun postIqamah(context: Context, name: String, notificationId: Int) {
        post(context, notificationId, simple(context, AlarmChannels.REMINDERS, context.getString(R.string.iqamah_title, name), context.getString(R.string.iqamah_text)))
    }

    /** The phone was off or asleep through the adhan: tell the user quietly, don't play late. */
    fun postLate(context: Context, name: String, prayerTime: Instant, zone: TimeZone, notificationId: Int) {
        post(context, notificationId, simple(context, AlarmChannels.SILENT, context.getString(R.string.late_title, name), context.getString(R.string.late_text, clock(prayerTime, zone))))
    }

    private fun simple(context: Context, channel: String, title: String, text: String): Notification =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_adhan)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(AlarmIntents.showToday(context))
            .setAutoCancel(true)
            .build()

    private fun post(context: Context, id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return // Alarm Health (FR-07) shows this as red.
        }
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    internal fun Intent.withRequest(request: AdhanRequest): Intent = apply {
        putExtra(EXTRA_PRAYER, request.prayer.name)
        putExtra(EXTRA_NAME, request.name)
        putExtra(EXTRA_PRAYER_TIME, request.prayerTime.toEpochMilliseconds())
        putExtra(EXTRA_MODE, request.mode.name)
        putExtra(EXTRA_SOUND, request.soundId)
        putExtra(EXTRA_TEST, request.isTest)
        putExtra(EXTRA_ZONE, request.timeZone.id)
        putExtra(EXTRA_CHIME, request.shortChime)
    }

    internal fun Intent.toRequest(): AdhanRequest? = try {
        AdhanRequest(
            prayer = Prayer.valueOf(getStringExtra(EXTRA_PRAYER) ?: return null),
            name = getStringExtra(EXTRA_NAME) ?: return null,
            prayerTime = Instant.fromEpochMilliseconds(getLongExtra(EXTRA_PRAYER_TIME, 0)),
            mode = AlertMode.valueOf(getStringExtra(EXTRA_MODE) ?: return null),
            soundId = getStringExtra(EXTRA_SOUND) ?: AdhanSounds.ALL.first().id,
            isTest = getBooleanExtra(EXTRA_TEST, false),
            timeZone = TimeZone.of(getStringExtra(EXTRA_ZONE) ?: "Asia/Singapore"),
            shortChime = getBooleanExtra(EXTRA_CHIME, false),
        )
    } catch (_: IllegalArgumentException) {
        null
    }

    private const val EXTRA_PRAYER = "prayer"
    private const val EXTRA_NAME = "name"
    private const val EXTRA_PRAYER_TIME = "prayerTime"
    private const val EXTRA_MODE = "mode"
    private const val EXTRA_SOUND = "sound"
    private const val EXTRA_TEST = "test"
    private const val EXTRA_ZONE = "zone"
    private const val EXTRA_CHIME = "chime"
}
