package com.deenhustle.app.qibla

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.qibla.AlignmentTracker
import com.deenhustle.app.core.qibla.Angles
import com.deenhustle.app.core.qibla.Cardinal
import com.deenhustle.app.core.qibla.CircularLowPass
import com.deenhustle.app.core.qibla.QiblaCalculator
import com.deenhustle.app.core.qibla.SolarPosition
import com.deenhustle.app.core.qibla.SunPosition
import com.deenhustle.app.data.LocationSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.time.Clock

data class QiblaState(
    /** Degrees from TRUE north. */
    val qiblaBearing: Double,
    val cardinal: Cardinal,
    val distanceKm: Double,
    val source: HeadingSource,
    /** Smoothed TRUE heading of the phone's top edge, or null before the first reading / without sensors. */
    val heading: Double?,
    /** Turn needed: positive = turn right. Null without a heading. */
    val offset: Double?,
    val aligned: Boolean,
    val accuracy: CompassAccuracy,
    val sun: SunPosition,
    /** Qibla relative to the sun: positive = qibla is to the right of the sun. */
    val qiblaFromSun: Double,
) {
    val needsCalibration: Boolean get() = source != HeadingSource.NONE && (accuracy == CompassAccuracy.LOW || accuracy == CompassAccuracy.UNRELIABLE)
    val sensorsUnreliable: Boolean get() = source == HeadingSource.NONE || accuracy == CompassAccuracy.UNRELIABLE
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QiblaViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    locationSettings: LocationSettings,
    private val clock: Clock,
) : ViewModel() {

    private val sensor = HeadingSensor(context, displayRotation = ::displayRotation)

    private val _alignedTick = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** Emits once each time the phone comes within ±3° (for the haptic tick). */
    val alignedTick: SharedFlow<Unit> = _alignedTick

    /** Collected only while the screen is visible, so sensors are off otherwise. */
    val state: StateFlow<QiblaState?> = locationSettings.location
        .flatMapLatest { loc -> stateFor(loc.point) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), null)

    private fun stateFor(point: GeoPoint): Flow<QiblaState> {
        val qibla = QiblaCalculator.bearing(point)
        val now = clock.now()
        val declination = GeomagneticField(point.latitude.toFloat(), point.longitude.toFloat(), 0f, now.toEpochMilliseconds()).declination.toDouble()
        val sun = SolarPosition.at(now, point)
        val base = QiblaState(
            qiblaBearing = qibla,
            cardinal = Angles.cardinal16(qibla),
            distanceKm = QiblaCalculator.distanceKm(point),
            source = sensor.source,
            heading = null,
            offset = null,
            aligned = false,
            accuracy = if (sensor.source == HeadingSource.NONE) CompassAccuracy.UNRELIABLE else CompassAccuracy.MEDIUM,
            sun = sun,
            qiblaFromSun = Angles.delta(sun.azimuth, qibla),
        )
        if (sensor.source == HeadingSource.NONE) return flowOf(base)
        val smoothing = CircularLowPass(alpha = 0.15)
        val alignment = AlignmentTracker()
        return sensor.readings().map { r ->
            val trueHeading = smoothing.update(Angles.normalize(r.magneticAzimuth + declination)) // magnetic → true north
            val offset = Angles.delta(trueHeading, qibla)
            if (alignment.update(offset)) _alignedTick.tryEmit(Unit)
            base.copy(heading = trueHeading, offset = offset, aligned = alignment.aligned, accuracy = r.accuracy)
        }.onStart { emit(base) }
    }

    /** Application context has no display of its own, so ask DisplayManager for the default one. */
    private fun displayRotation(): Int =
        context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
}
