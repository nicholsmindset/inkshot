package com.deenhustle.app.core.qibla

import com.deenhustle.app.core.GeoPoint
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import kotlin.time.Instant

/** Sun position for the qibla "sun direction" hint (FR-11 fallback). */
data class SunPosition(
    /** Degrees clockwise from true north. */
    val azimuth: Double,
    /** Degrees above the horizon (geometric, no refraction). */
    val elevation: Double,
) {
    val isUp: Boolean get() = elevation > 2.0 // low sun is hard to use and often hidden
}

/**
 * NOAA solar position approximation (accurate to well under a degree for these years) — plenty
 * for "the qibla is 24° to the right of the sun".
 */
object SolarPosition {
    fun at(instant: Instant, point: GeoPoint): SunPosition {
        val jd = instant.toEpochMilliseconds() / 86_400_000.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0 // Julian centuries since J2000

        val l0 = Angles.normalize(280.46646 + t * (36000.76983 + 0.0003032 * t))
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val mr = Math.toRadians(m)
        val c = sin(mr) * (1.914602 - t * (0.004817 + 0.000014 * t)) + sin(2 * mr) * (0.019993 - 0.000101 * t) + sin(3 * mr) * 0.000289
        val trueLong = l0 + c
        val omega = 125.04 - 1934.136 * t
        val lambda = trueLong - 0.00569 - 0.00478 * sin(Math.toRadians(omega))
        val eps0 = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val eps = eps0 + 0.00256 * cos(Math.toRadians(omega))
        val decl = asin(sin(Math.toRadians(eps)) * sin(Math.toRadians(lambda)))

        val y = tan(Math.toRadians(eps / 2)).let { it * it }
        val l0r = Math.toRadians(l0)
        val eqTimeMin = 4 * Math.toDegrees(
            y * sin(2 * l0r) - 2 * e * sin(mr) + 4 * e * y * sin(mr) * cos(2 * l0r) -
                0.5 * y * y * sin(4 * l0r) - 1.25 * e * e * sin(2 * mr),
        )

        val utcMinutes = (instant.toEpochMilliseconds() % 86_400_000L).let { if (it < 0) it + 86_400_000L else it } / 60_000.0
        val trueSolarMin = ((utcMinutes + eqTimeMin + 4 * point.longitude) % 1440 + 1440) % 1440
        val hourAngle = Math.toRadians(trueSolarMin / 4 - 180)

        val lat = Math.toRadians(point.latitude)
        val cosZenith = (sin(lat) * sin(decl) + cos(lat) * cos(decl) * cos(hourAngle)).coerceIn(-1.0, 1.0)
        val zenith = acos(cosZenith)
        val elevation = 90 - Math.toDegrees(zenith)

        val sinZ = sin(zenith)
        val azimuth = if (sinZ < 1e-9) {
            180.0
        } else {
            val cosAz = ((sin(lat) * cosZenith - sin(decl)) / (cos(lat) * sinZ)).coerceIn(-1.0, 1.0)
            val az = Math.toDegrees(acos(cosAz))
            if (hourAngle > 0) Angles.normalize(az + 180) else Angles.normalize(540 - az)
        }
        return SunPosition(azimuth, elevation)
    }
}
