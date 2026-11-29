package com.deenhustle.app.core.fajrrise

import kotlinx.serialization.Serializable

/** How Fajr Rise must be dismissed (FR-08). */
@Serializable
enum class DismissMission { NONE, STEPS, QR }

/**
 * Fajr Rise: a real alarm clock for Fajr, separate from the adhan (FR-08). Off by default.
 * Persisted inside AlarmSettings (device-protected), so it is rescheduled before first unlock.
 */
@Serializable
data class FajrRiseSettings(
    val enabled: Boolean = false,
    /** Minutes relative to Subuh: −10 (before) … +20 (after). */
    val offsetMinutes: Int = 0,
    /** How many times it may be snoozed: 0–3. */
    val snoozeLimit: Int = 2,
    val snoozeMinutes: Int = 5,
    val mission: DismissMission = DismissMission.NONE,
    val steps: Int = 30,
    /** Random per-install token encoded in the printable QR; null until the user generates it. */
    val qrToken: String? = null,
) {
    init {
        require(offsetMinutes in OFFSET_RANGE) { "offset must be in $OFFSET_RANGE" }
        require(snoozeLimit in SNOOZE_RANGE) { "snooze limit must be in $SNOOZE_RANGE" }
        require(snoozeMinutes in 1..15)
        require(steps in STEPS_RANGE) { "steps must be in $STEPS_RANGE" }
        require(mission != DismissMission.QR || qrToken != null) { "QR mission needs a generated QR code" }
    }

    companion object {
        val OFFSET_RANGE = -10..20
        val SNOOZE_RANGE = 0..3
        val STEPS_RANGE = 10..200
    }
}

/** Walk-N-steps mission, fed by TYPE_STEP_COUNTER (cumulative since boot). */
class StepMission(private val target: Int) {
    private var baseline: Float? = null
    var walked: Int = 0
        private set
    val done: Boolean get() = walked >= target
    val remaining: Int get() = (target - walked).coerceAtLeast(0)

    /** [cumulative] is the raw step-counter value; the first reading sets the baseline. */
    fun onCounter(cumulative: Float) {
        val b = baseline ?: cumulative.also { baseline = it }
        walked = (cumulative - b).toInt().coerceAtLeast(0)
    }
}

/** The printable QR (generated in-app; nothing leaves the device). */
object FajrRiseQr {
    private const val PREFIX = "deenhustle-fajrrise:v1:"

    fun payload(token: String): String = PREFIX + token

    fun matches(scanned: String?, token: String?): Boolean =
        token != null && scanned?.trim() == payload(token)

    /** 128-bit random token, hex. [random] is injectable for tests. */
    fun newToken(random: java.util.Random = java.security.SecureRandom()): String =
        ByteArray(16).also { random.nextBytes(it) }.joinToString("") { "%02x".format(it) }
}

/**
 * Which mission actually runs at ring time. A chosen mission that can't run (no step sensor,
 * permission revoked, camera denied) falls back to the other one, and only if neither can run, to
 * a plain dismiss — so nobody is ever trapped by an alarm they cannot turn off.
 */
fun effectiveMission(
    chosen: DismissMission,
    stepsAvailable: Boolean,
    qrAvailable: Boolean,
): DismissMission = when (chosen) {
    DismissMission.NONE -> DismissMission.NONE
    DismissMission.STEPS -> if (stepsAvailable) DismissMission.STEPS else if (qrAvailable) DismissMission.QR else DismissMission.NONE
    DismissMission.QR -> if (qrAvailable) DismissMission.QR else if (stepsAvailable) DismissMission.STEPS else DismissMission.NONE
}
