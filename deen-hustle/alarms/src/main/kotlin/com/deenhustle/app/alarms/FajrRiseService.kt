package com.deenhustle.app.alarms

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.deenhustle.app.alarms.AlarmNotifier.toRequest
import com.deenhustle.app.alarms.AlarmNotifier.withRequest
import com.deenhustle.app.core.alarm.AlarmRequestCodes
import com.deenhustle.app.core.fajrrise.DismissMission
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** What the full-screen Fajr Rise activity shows. */
data class RiseState(val request: AdhanRequest, val settings: FajrRiseSettings, val snoozeCount: Int) {
    val snoozesLeft: Int get() = (settings.snoozeLimit - snoozeCount).coerceAtLeast(0)
}

/**
 * Fajr Rise (FR-08): a real alarm clock. Loops the Fajr sound with volume rising from quiet to full
 * over 60 s, plus vibration. Volume keys do NOT stop it. It stops only by Snooze (within the limit)
 * or Dismiss — and Dismiss needs the mission when one is set. After 10 minutes it snoozes itself if
 * snoozes remain, otherwise it goes quiet (an alarm must never ring forever).
 */
@AndroidEntryPoint
class FajrRiseService : Service() {

    @Inject lateinit var scheduler: AdhanScheduler
    @Inject lateinit var clock: Clock

    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var startedAt = 0L

    private val ramp = object : Runnable {
        override fun run() {
            val elapsed = (System.currentTimeMillis() - startedAt) / 1000f
            val v = (MIN_VOLUME + (1f - MIN_VOLUME) * elapsed / RAMP_SECONDS).coerceAtMost(1f)
            player?.setVolume(v, v)
            if (v < 1f) handler.postDelayed(this, 1_000)
        }
    }
    private val timeout = Runnable { onTimeout() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SNOOZE -> snooze()
            ACTION_DISMISS -> dismiss(missionDone = intent.getBooleanExtra(EXTRA_MISSION_DONE, false))
            else -> start(intent)
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent?) {
        val request = intent?.toRequest()
        val settings = intent?.getStringExtra(EXTRA_SETTINGS)?.let { runCatching { json.decodeFromString(FajrRiseSettings.serializer(), it) }.getOrNull() }
        if (request == null || settings == null) {
            stopAll()
            return
        }
        release()
        val state = RiseState(request, settings, intent.getIntExtra(EXTRA_SNOOZE, 0))
        _state.value = state
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(state), type)
        startedAt = System.currentTimeMillis()
        play(request)
        vibrator().vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0))
        handler.postDelayed(timeout, MAX_RING_MS)
    }

    private fun play(request: AdhanRequest) {
        player = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            setDataSource(applicationContext, AdhanSounds.uri(applicationContext, AdhanSounds.byId(request.soundId)))
            isLooping = true
            setVolume(MIN_VOLUME, MIN_VOLUME)
            setOnPreparedListener {
                it.start()
                handler.post(ramp)
            }
            setOnErrorListener { _, _, _ -> true } // vibration continues; never crash an alarm
            prepareAsync()
        }
    }

    private fun notification(state: RiseState): android.app.Notification {
        val r = state.request
        val b = NotificationCompat.Builder(this, AlarmChannels.adhanChannelId(AdhanSounds.byId(r.soundId).id))
            .setSmallIcon(R.drawable.ic_stat_adhan)
            .setContentTitle(getString(R.string.rise_title))
            .setContentText(getString(R.string.rise_text, r.name, AlarmNotifier.clock(r.prayerTime, r.timeZone)))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true) // the service plays the sound
            .setContentIntent(FajrRiseActivity.pendingIntent(this))
        if (AlarmNotifier.canUseFullScreenIntent(this)) b.setFullScreenIntent(FajrRiseActivity.pendingIntent(this), true)
        if (state.snoozesLeft > 0) b.addAction(0, resources.getQuantityString(R.plurals.action_snooze, state.snoozesLeft, state.snoozesLeft), actionIntent(this, ACTION_SNOOZE))
        if (state.settings.mission == DismissMission.NONE) b.addAction(0, getString(R.string.action_dismiss), actionIntent(this, ACTION_DISMISS))
        else b.setSubText(getString(R.string.rise_open_to_dismiss))
        return b.build()
    }

    private fun snooze() {
        val s = _state.value ?: return stopAll()
        if (s.snoozesLeft <= 0) return // limit reached: Snooze is not offered
        val at = clock.now() + s.settings.snoozeMinutes.minutes
        scope.launch { scheduler.scheduleFajrRise(at, s.snoozeCount + 1, AlarmRequestCodes.FAJR_RISE_SNOOZE) }
        stopAll()
    }

    private fun dismiss(missionDone: Boolean) {
        val s = _state.value ?: return stopAll()
        // With a mission, only the activity (after the mission, or after its safety fallback) may dismiss.
        if (s.settings.mission != DismissMission.NONE && !missionDone) return
        stopAll()
    }

    private fun onTimeout() {
        val s = _state.value
        if (s != null && s.snoozesLeft > 0) snooze() else stopAll()
    }

    private fun stopAll() {
        release()
        _state.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun release() {
        handler.removeCallbacks(ramp)
        handler.removeCallbacks(timeout)
        player?.run { runCatching { stop() }; release() }
        player = null
        vibrator().cancel()
    }

    override fun onDestroy() {
        release()
        _state.value = null
        scope.cancel()
        super.onDestroy()
    }

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)

    companion object {
        private const val NOTIFICATION_ID = 45
        private const val ACTION_SNOOZE = "com.deenhustle.app.alarms.action.RISE_SNOOZE"
        private const val ACTION_DISMISS = "com.deenhustle.app.alarms.action.RISE_DISMISS"
        private const val EXTRA_SETTINGS = "riseSettings"
        private const val EXTRA_SNOOZE = "snooze"
        private const val EXTRA_MISSION_DONE = "missionDone"
        private const val MIN_VOLUME = 0.05f
        private const val RAMP_SECONDS = 60f
        private const val MAX_RING_MS = 10 * 60_000L
        private val json = Json { ignoreUnknownKeys = true }

        private val _state = MutableStateFlow<RiseState?>(null)
        val state: StateFlow<RiseState?> = _state.asStateFlow()

        fun start(context: Context, request: AdhanRequest, settings: FajrRiseSettings, snoozeCount: Int) {
            val intent = Intent(context, FajrRiseService::class.java)
                .withRequest(request)
                .putExtra(EXTRA_SETTINGS, json.encodeToString(FajrRiseSettings.serializer(), settings))
                .putExtra(EXTRA_SNOOZE, snoozeCount)
            ContextCompat.startForegroundService(context, intent)
        }

        fun snooze(context: Context) = context.startService(Intent(context, FajrRiseService::class.java).setAction(ACTION_SNOOZE))

        fun dismiss(context: Context, missionDone: Boolean) =
            context.startService(Intent(context, FajrRiseService::class.java).setAction(ACTION_DISMISS).putExtra(EXTRA_MISSION_DONE, missionDone))

        private fun actionIntent(context: Context, action: String): PendingIntent =
            PendingIntent.getService(context, action.hashCode(), Intent(context, FajrRiseService::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
