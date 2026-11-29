package com.deenhustle.app.alarms

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes

/**
 * Notification channels (CLAUDE.md): one per adhan sound + "Reminders" + "Silent".
 *
 * A channel's sound is immutable after creation, so ids are versioned and NEVER edited — a new
 * sound means a new channel id. Creating an existing channel again only updates its name.
 *
 * Adhan channels carry the adhan as their sound. Normally AdhanPlaybackService plays the audio
 * itself (so it can be stopped by the volume key) and posts on the channel with setSilent(true);
 * if the service cannot start, the fallback notification on the same channel plays the adhan.
 */
object AlarmChannels {
    private const val GROUP_ADHAN = "adhan"
    const val REMINDERS = "reminders_v1"
    const val SILENT = "silent_v1"

    fun adhanChannelId(soundId: String) = "adhan_${soundId}_v1"

    fun ensure(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannelGroup(NotificationChannelGroup(GROUP_ADHAN, context.getString(R.string.channel_group_adhan)))

        val alarmAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val adhanChannels = AdhanSounds.ALL.map { sound ->
            NotificationChannel(
                adhanChannelId(sound.id),
                context.getString(R.string.channel_adhan, context.getString(sound.label)),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                group = GROUP_ADHAN
                description = context.getString(R.string.channel_adhan_description)
                setSound(AdhanSounds.uri(context, sound), alarmAudio)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        }
        val reminders = NotificationChannel(REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = context.getString(R.string.channel_reminders_description)
        }
        val silent = NotificationChannel(SILENT, context.getString(R.string.channel_silent), NotificationManager.IMPORTANCE_LOW).apply {
            description = context.getString(R.string.channel_silent_description)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannels(adhanChannels + reminders + silent)
    }
}
