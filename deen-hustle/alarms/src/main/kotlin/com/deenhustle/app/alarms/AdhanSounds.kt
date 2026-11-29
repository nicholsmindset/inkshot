package com.deenhustle.app.alarms

import android.content.Context
import android.net.Uri
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.core.net.toUri

/**
 * Catalogue of adhan sounds. Each id gets its own notification channel (sound is fixed per channel),
 * so an id must never be reused for different audio. See alarms/AUDIO.md.
 */
data class AdhanSound(
    val id: String,
    @param:RawRes val rawRes: Int,
    @param:StringRes val label: Int,
    /** Licence / provenance of the recording. */
    val source: String,
)

object AdhanSounds {
    val ALL: List<AdhanSound> = listOf(
        AdhanSound("placeholder_a", R.raw.placeholder_a, R.string.sound_placeholder_a, "PLACEHOLDER — generated bell tones, CC0 (tools/gen_placeholder_audio.py)"),
        AdhanSound("placeholder_b", R.raw.placeholder_b, R.string.sound_placeholder_b, "PLACEHOLDER — generated bell tones, CC0 (tools/gen_placeholder_audio.py)"),
    )

    /** Unknown ids (e.g. a sound removed in an update) fall back to the first sound, never to silence. */
    fun byId(id: String): AdhanSound = ALL.firstOrNull { it.id == id } ?: ALL.first()

    fun uri(context: Context, sound: AdhanSound): Uri =
        "android.resource://${context.packageName}/${sound.rawRes}".toUri()
}
