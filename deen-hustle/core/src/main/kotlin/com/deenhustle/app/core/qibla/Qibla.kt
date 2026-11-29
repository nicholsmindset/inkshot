package com.deenhustle.app.core.qibla

import com.deenhustle.app.core.GeoPoint
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** FR-11. Pure maths; the Android layer supplies sensor headings. */
object QiblaCalculator {
    /** The Kaaba, Makkah. */
    val KAABA = GeoPoint(21.4225, 39.8262)
    private const val EARTH_RADIUS_KM = 6371.0

    /** Initial great-circle bearing from [from] to the Kaaba, degrees clockwise from TRUE north, 0..360. */
    fun bearing(from: GeoPoint): Double {
        val φ1 = Math.toRadians(from.latitude)
        val φ2 = Math.toRadians(KAABA.latitude)
        val Δλ = Math.toRadians(KAABA.longitude - from.longitude)
        val y = sin(Δλ) * cos(φ2)
        val x = cos(φ1) * sin(φ2) - sin(φ1) * cos(φ2) * cos(Δλ)
        return Angles.normalize(Math.toDegrees(atan2(y, x)))
    }

    /** Great-circle distance to the Kaaba (haversine). */
    fun distanceKm(from: GeoPoint): Double {
        val φ1 = Math.toRadians(from.latitude)
        val φ2 = Math.toRadians(KAABA.latitude)
        val dφ = φ2 - φ1
        val dλ = Math.toRadians(KAABA.longitude - from.longitude)
        val a = sin(dφ / 2) * sin(dφ / 2) + cos(φ1) * cos(φ2) * sin(dλ / 2) * sin(dλ / 2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(a))
    }
}

object Angles {
    fun normalize(deg: Double): Double = ((deg % 360) + 360) % 360

    /** Signed shortest turn from [from] to [to], in (-180, 180]. Positive = turn right (clockwise). */
    fun delta(from: Double, to: Double): Double {
        val d = normalize(to - from)
        return if (d > 180) d - 360 else d
    }

    /** 16-point compass name for [deg] (true bearing). */
    fun cardinal16(deg: Double): Cardinal = Cardinal.entries[((normalize(deg) / 22.5).roundToInt()) % 16]
}

enum class Cardinal { N, NNE, NE, ENE, E, ESE, SE, SSE, S, SSW, SW, WSW, W, WNW, NW, NNW }

/**
 * Low-pass filter for headings. Averages on the unit circle (sin/cos) so 359° → 1° does not swing
 * through 180°. [alpha] 0..1: higher follows faster, lower is smoother.
 */
class CircularLowPass(private val alpha: Double = 0.15) {
    private var s = 0.0
    private var c = 0.0
    private var initialised = false

    fun update(deg: Double): Double {
        val r = Math.toRadians(deg)
        if (!initialised) {
            s = sin(r); c = cos(r); initialised = true
        } else {
            s += alpha * (sin(r) - s)
            c += alpha * (cos(r) - c)
        }
        return Angles.normalize(Math.toDegrees(atan2(s, c)))
    }

    fun reset() {
        initialised = false
    }
}

/** ±3° "Aligned" with a little hysteresis so it doesn't flicker at the edge. */
class AlignmentTracker(private val enterDeg: Double = 3.0, private val exitDeg: Double = 4.5) {
    var aligned: Boolean = false
        private set

    /** Returns true exactly when alignment is gained (for the haptic tick). */
    fun update(offsetDeg: Double): Boolean {
        val a = abs(offsetDeg)
        val was = aligned
        aligned = if (aligned) a <= exitDeg else a <= enterDeg
        return aligned && !was
    }
}
