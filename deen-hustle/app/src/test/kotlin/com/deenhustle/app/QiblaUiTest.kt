package com.deenhustle.app

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.qibla.Angles
import com.deenhustle.app.core.qibla.QiblaCalculator
import com.deenhustle.app.core.qibla.SunPosition
import com.deenhustle.app.qibla.CompassAccuracy
import com.deenhustle.app.qibla.HeadingSource
import com.deenhustle.app.qibla.QiblaContent
import com.deenhustle.app.qibla.QiblaState
import com.deenhustle.app.ui.theme.DeenHustleTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QiblaUiTest {

    @get:Rule val compose = createComposeRule()

    private val qibla = QiblaCalculator.bearing(GeoPoint.SINGAPORE) // ~293°

    private fun state(
        heading: Double? = null,
        aligned: Boolean = false,
        accuracy: CompassAccuracy = CompassAccuracy.HIGH,
        source: HeadingSource = HeadingSource.ROTATION_VECTOR,
        sun: SunPosition = SunPosition(azimuth = 245.0, elevation = 40.0),
    ) = QiblaState(
        qiblaBearing = qibla,
        cardinal = Angles.cardinal16(qibla),
        distanceKm = QiblaCalculator.distanceKm(GeoPoint.SINGAPORE),
        source = source,
        heading = heading,
        offset = heading?.let { Angles.delta(it, qibla) },
        aligned = aligned,
        accuracy = accuracy,
        sun = sun,
        qiblaFromSun = Angles.delta(sun.azimuth, qibla),
    )

    private fun show(s: QiblaState, fontScale: Float = 1f) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) { DeenHustleTheme { QiblaContent(s) } }
        }
    }

    @Test
    fun showsBearingInDegreesAndWords() {
        show(state(heading = 270.0))
        compose.onNodeWithText("Qibla: 293° from true north (west-north-west)").assertIsDisplayed()
    }

    @Test
    fun tellsWhichWayToTurn() {
        show(state(heading = 270.0))
        compose.onNode(hasText("Turn right 23°") and hasContentDescription("Turn right 23°")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun turnLeftWhenPastIt() {
        show(state(heading = 303.0))
        compose.onNodeWithText("Turn left 10°").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun alignedIsTextNotJustColour() {
        show(state(heading = qibla + 1, aligned = true))
        compose.onNodeWithText("Aligned ✓ Facing the qibla").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Compass accuracy: High (about ±3°)")).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Without the compass")).assertDoesNotExist()
    }

    @Test
    fun lowAccuracyShowsFigureEightGuideAndFallback() {
        show(state(heading = 280.0, accuracy = CompassAccuracy.LOW))
        compose.onNodeWithText("Calibrate the compass").performScrollTo().assertIsDisplayed()
        compose.onNode(hasContentDescription("figure-8", substring = true)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Compass accuracy: Low (could be ±30° or more)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Face the sun, then turn 48° to the right.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun noSensorFallsBackToDegreesAndSun() {
        show(state(source = HeadingSource.NONE, accuracy = CompassAccuracy.UNRELIABLE))
        compose.onNodeWithText("This phone has no compass sensor", substring = true).assertIsDisplayed()
        compose.onNode(hasText("Turn right", substring = true)).assertDoesNotExist()
        compose.onNodeWithText("Face 293° from true north, roughly west-north-west.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The sun is now at 245° (west-south-west).").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sunBelowHorizonSaysSo() {
        show(state(source = HeadingSource.NONE, accuracy = CompassAccuracy.UNRELIABLE, sun = SunPosition(250.0, -10.0)))
        compose.onNodeWithText("The sun is too low to use now", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun readableAt200PercentFont() {
        show(state(heading = 280.0, accuracy = CompassAccuracy.LOW), fontScale = 2f)
        compose.onNodeWithText("Turn right 13°").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Calibrate the compass").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Face the sun, then turn 48° to the right.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("km to the Kaaba", substring = true).performScrollTo().assertIsDisplayed()
    }
}
