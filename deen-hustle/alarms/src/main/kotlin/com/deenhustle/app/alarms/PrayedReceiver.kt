package com.deenhustle.app.alarms

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.net.toUri
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.data.track.TrackerRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * The adhan notification's "I've prayed" action (FR-10): logs the prayer as on time (unless the
 * user already logged it), stops the adhan and clears the notification. Not direct-boot aware: the
 * tracker lives in credential-protected storage.
 */
@AndroidEntryPoint
class PrayedReceiver : BroadcastReceiver() {

    @Inject lateinit var tracker: TrackerRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val prayer = intent.getStringExtra(EXTRA_PRAYER)?.let { runCatching { Prayer.valueOf(it) }.getOrNull() } ?: return
        val date = intent.getStringExtra(EXTRA_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION, -1)
        AdhanPlaybackService.stop(context)
        if (notificationId >= 0) AlarmNotifier.cancel(context, notificationId)
        val pending = goAsync()
        scope.launch {
            try {
                tracker.logIfAbsent(date, prayer, PrayerStatus.ON_TIME)
            } catch (e: Exception) {
                Log.e("PrayedReceiver", "Logging failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION = "com.deenhustle.app.alarms.action.PRAYED"
        private const val EXTRA_PRAYER = "prayer"
        private const val EXTRA_DATE = "date"
        private const val EXTRA_NOTIFICATION = "notification"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun pendingIntent(context: Context, request: AdhanRequest, notificationId: Int): PendingIntent {
            val date = request.prayerTime.toLocalDateTime(request.timeZone).date
            val intent = Intent(context, PrayedReceiver::class.java)
                .setAction(ACTION)
                .setData("deenhustle://prayed/$date/${request.prayer.name}".toUri()) // unique per prayer
                .putExtra(EXTRA_PRAYER, request.prayer.name)
                .putExtra(EXTRA_DATE, date.toString())
                .putExtra(EXTRA_NOTIFICATION, notificationId)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
