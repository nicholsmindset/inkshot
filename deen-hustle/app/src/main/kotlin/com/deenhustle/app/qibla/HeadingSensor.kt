package com.deenhustle.app.qibla

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class HeadingSource { ROTATION_VECTOR, ACCEL_MAG, NONE }

/** Mirrors SensorManager.SENSOR_STATUS_*; LOW/UNRELIABLE show the figure-8 calibration guide. */
enum class CompassAccuracy { HIGH, MEDIUM, LOW, UNRELIABLE }

data class HeadingReading(
    /** Degrees clockwise from MAGNETIC north, for the top edge of the screen. */
    val magneticAzimuth: Double,
    val accuracy: CompassAccuracy,
)

/**
 * Device heading (FR-11): TYPE_ROTATION_VECTOR (sensor fusion) when available, otherwise
 * accelerometer + magnetometer. The magnetometer is also registered for its accuracy reports, which
 * drive calibration. Cold flow: sensors run only while collected (i.e. while Qibla is on screen).
 */
class HeadingSensor(context: Context, private val displayRotation: () -> Int) {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val rotationVector: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    val source: HeadingSource = when {
        rotationVector != null -> HeadingSource.ROTATION_VECTOR
        accelerometer != null && magnetometer != null -> HeadingSource.ACCEL_MAG
        else -> HeadingSource.NONE
    }

    fun readings(): Flow<HeadingReading> = callbackFlow {
        val sm = sensors
        if (sm == null || source == HeadingSource.NONE) {
            close()
            return@callbackFlow
        }
        val r = FloatArray(9)
        val remapped = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var haveGravity = false
        var haveMag = false
        var accuracy = CompassAccuracy.MEDIUM

        fun emitFrom(matrix: FloatArray) {
            val (x, y) = when (displayRotation()) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(matrix, x, y, remapped)
            SensorManager.getOrientation(remapped, orientation)
            trySend(HeadingReading(Math.toDegrees(orientation[0].toDouble()), accuracy))
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(r, event.values)
                        emitFrom(r)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        lowPass(event.values, gravity, haveGravity); haveGravity = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        lowPass(event.values, geomagnetic, haveMag); haveMag = true
                        if (source == HeadingSource.ACCEL_MAG && haveGravity &&
                            SensorManager.getRotationMatrix(r, null, gravity, geomagnetic)
                        ) {
                            emitFrom(r)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, status: Int) {
                if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD || sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    accuracy = when (status) {
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracy.HIGH
                        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracy.MEDIUM
                        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> CompassAccuracy.LOW
                        else -> CompassAccuracy.UNRELIABLE
                    }
                }
            }
        }

        if (source == HeadingSource.ROTATION_VECTOR) {
            sm.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_UI)
            magnetometer?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) } // accuracy only
        } else {
            sm.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            sm.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)
        }
        awaitClose { sm.unregisterListener(listener) }
    }

    private fun lowPass(input: FloatArray, output: FloatArray, initialised: Boolean) {
        for (i in 0..2) output[i] = if (initialised) output[i] + 0.2f * (input[i] - output[i]) else input[i]
    }
}
