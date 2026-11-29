package com.deenhustle.app.core.qibla

import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.SingaporeTimeZone
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.math.abs

class QiblaTest {

    @Test
    fun `singapore qibla is about 293 degrees`() {
        val b = QiblaCalculator.bearing(GeoPoint.SINGAPORE)
        assertEquals(293.0, b, 0.5)
        assertEquals(Cardinal.WNW, Angles.cardinal16(b))
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        // Reference bearings from standard qibla tables (great circle), ±0.5°.
        "Kuala Lumpur, 3.1390, 101.6869, 292.5",
        "London, 51.5074, -0.1278, 119.0",
        "New York, 40.7128, -74.0060, 58.5",
        "Jakarta, -6.2088, 106.8456, 295.1",
        "Sydney, -33.8688, 151.2093, 277.5",
    )
    fun `reference cities`(name: String, lat: Double, lon: Double, expected: Double) {
        assertEquals(expected, QiblaCalculator.bearing(GeoPoint(lat, lon)), 0.6, name)
    }

    @Test
    fun `distance from singapore is about 7270 km`() {
        assertEquals(7268.0, QiblaCalculator.distanceKm(GeoPoint.SINGAPORE), 30.0)
    }

    @Test
    fun `delta takes the short way round`() {
        assertEquals(20.0, Angles.delta(350.0, 10.0), 1e-9) // turn right
        assertEquals(-20.0, Angles.delta(10.0, 350.0), 1e-9) // turn left
        assertEquals(180.0, Angles.delta(0.0, 180.0), 1e-9)
        assertEquals(0.0, Angles.delta(293.0, 293.0), 1e-9)
    }

    @Test
    fun `low pass crosses north without swinging through south`() {
        val f = CircularLowPass(alpha = 0.5)
        f.update(355.0)
        val v = f.update(5.0)
        assertTrue(v > 355.0 || v < 5.0, "got $v")
        // Converges to a steady input.
        repeat(50) { f.update(293.0) }
        assertEquals(293.0, f.update(293.0), 0.01)
    }

    @Test
    fun `aligned within 3 degrees with hysteresis and one tick on entry`() {
        val t = AlignmentTracker()
        assertFalse(t.update(10.0))
        assertTrue(t.update(2.9)) // entered: tick
        assertFalse(t.update(1.0)) // still aligned, no second tick
        assertTrue(t.aligned)
        assertFalse(t.update(4.0)) // inside hysteresis: stays aligned
        assertTrue(t.aligned)
        t.update(5.0)
        assertFalse(t.aligned)
        assertFalse(t.update(3.5)) // must come back within 3 to re-align
        assertTrue(t.update(-3.0))
    }

    private fun sg(h: Int, m: Int) = LocalDateTime(2026, 11, 29, h, m).toInstant(SingaporeTimeZone)

    @Test
    fun `sun near solar noon in singapore is high in the south`() {
        val sun = SolarPosition.at(sg(12, 54), GeoPoint.SINGAPORE) // Zohor 12:55 = transit + ~1 min
        assertEquals(67.1, sun.elevation, 1.0) // 90 − (1.35° + 21.5° declination)
        assertTrue(abs(Angles.delta(sun.azimuth, 180.0)) < 4.0, "azimuth ${sun.azimuth}")
    }

    @Test
    fun `sun at MUIS syuruk is on the horizon in the east-south-east`() {
        val sun = SolarPosition.at(sg(6, 52), GeoPoint.SINGAPORE)
        assertEquals(0.0, sun.elevation, 1.5)
        assertEquals(111.6, sun.azimuth, 1.5)
        assertFalse(sun.isUp)
    }

    @Test
    fun `sun at night is below the horizon`() {
        assertFalse(SolarPosition.at(sg(23, 0), GeoPoint.SINGAPORE).isUp)
    }
}
