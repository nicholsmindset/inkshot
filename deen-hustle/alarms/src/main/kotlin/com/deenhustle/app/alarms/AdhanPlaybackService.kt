package com.deenhustle.app.alarms

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.deenhustle.app.alarms.AlarmNotifier.toRequest
import com.deenhustle.app.alarms.AlarmNotifier.withRequest
import com.deenhustle.app.core.alarm.AlertMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Plays one adhan as a foreground service (type mediaPlayback) — FR-05.
 * SOUND: plays the adhan on the alarm stream. VIBRATE: vibrates, no audio.
 * Stops on: the notification's Stop action, swiping the notification, the full-screen Stop button,
 * any volume key (via a remote-volume MediaSession), end of audio, or a safety timeout.
 */
class AdhanPlaybackService : Service() {

    private var player: MediaPlayer? = null
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private val stopRunnable = Runnable { stopAdhan() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAdhan()
            return START_NOT_STICKY
        }
        val request = intent?.toRequest()
        if (request == null) {
            stopAdhan()
            return START_NOT_STICKY
        }
        releasePlayback()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, AlarmNotifier.PLAYING_NOTIFICATION_ID, AlarmNotifier.buildPlaying(this, request), type)
        _playing.value = request

        when (request.mode) {
            AlertMode.SOUND -> play(request)
            AlertMode.VIBRATE -> {
                vibrate()
                if (request.shortChime) playChime()
            }
            AlertMode.SILENT -> stopAdhan()
        }
        startVolumeKeySession()
        handler.postDelayed(stopRunnable, MAX_PLAY_MS)
        return START_NOT_STICKY
    }

    private fun play(request: AdhanRequest) {
        val sound = AdhanSounds.byId(request.soundId)
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            setDataSource(applicationContext, AdhanSounds.uri(applicationContext, sound))
            setOnPreparedListener { it.start() }
            setOnCompletionListener { stopAdhan() }
            setOnErrorListener { _, _, _ ->
                // Audio failed: let the channel play the adhan instead, then stop.
                AlarmNotifier.postFallbackAdhan(applicationContext, request, FALLBACK_NOTIFICATION_ID)
                stopAdhan()
                true
            }
            prepareAsync()
        }
    }

    /** Work profile: one short chime on the alarm stream, alongside the vibration. */
    private fun playChime() {
        player = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            setDataSource(applicationContext, "android.resource://${applicationContext.packageName}/${R.raw.chime_short}".toUri())
            setOnPreparedListener { it.start() }
            setOnErrorListener { _, _, _ -> true }
            prepareAsync()
        }
    }

    private fun vibrate() {
        val pattern = longArrayOf(0, 600, 400, 600, 400, 600, 1200)
        vibrator().vibrate(VibrationEffect.createWaveform(pattern, -1))
        handler.postDelayed(stopRunnable, pattern.sum() + 500)
    }

    /** A remote-playback session receives volume key presses while active; any press stops the adhan. */
    private fun startVolumeKeySession() {
        session = MediaSession(this, "adhan").apply {
            setPlaybackToRemote(object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 1, 1) {
                override fun onAdjustVolume(direction: Int) = stopAdhan()
            })
            setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 0, 1f).build())
            isActive = true
        }
    }

    private fun stopAdhan() {
        releasePlayback()
        _playing.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releasePlayback() {
        handler.removeCallbacks(stopRunnable)
        player?.run { runCatching { stop() }; release() }
        player = null
        vibrator().cancel()
        session?.run { isActive = false; release() }
        session = null
    }

    override fun onDestroy() {
        releasePlayback()
        _playing.value = null
        super.onDestroy()
    }

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }

    companion object {
        private const val ACTION_STOP = "com.deenhustle.app.alarms.action.STOP_ADHAN"
        private const val FALLBACK_NOTIFICATION_ID = 43
        /** Safety net: no adhan plays longer than this. */
        private const val MAX_PLAY_MS = 7 * 60_000L

        private val _playing = MutableStateFlow<AdhanRequest?>(null)
        /** The adhan currently playing, or null. The full-screen activity closes when this clears. */
        val playing: StateFlow<AdhanRequest?> = _playing.asStateFlow()

        /** Throws if Android refuses to start a foreground service now; the caller falls back. */
        fun start(context: Context, request: AdhanRequest) {
            ContextCompat.startForegroundService(context, Intent(context, AdhanPlaybackService::class.java).withRequest(request))
        }

        fun stopPendingIntent(context: Context): PendingIntent = PendingIntent.getService(
            context, 0,
            Intent(context, AdhanPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun stop(context: Context) {
            if (_playing.value != null) context.startService(Intent(context, AdhanPlaybackService::class.java).setAction(ACTION_STOP))
        }
    }
}
