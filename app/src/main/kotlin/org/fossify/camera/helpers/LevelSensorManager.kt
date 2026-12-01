package org.fossify.camera.helpers

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface

class LevelSensorManager(
    context: Context,
    private val displayRotation: () -> Int,
    private val onOrientationChanged: (pitch: Float, roll: Float) -> Unit,
) {
    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magneticFieldSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val accelerometerReading = FloatArray(3)
    private val magnetometerReading = FloatArray(3)
    private var hasAccelerometerReading = false
    private var hasMagnetometerReading = false

    private val sensorEventListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    publishOrientation()
                }

                Sensor.TYPE_ACCELEROMETER -> {
                    System.arraycopy(event.values, 0, accelerometerReading, 0, event.values.size)
                    hasAccelerometerReading = true
                    publishOrientationFromLegacySensors()
                }

                Sensor.TYPE_MAGNETIC_FIELD -> {
                    System.arraycopy(event.values, 0, magnetometerReading, 0, event.values.size)
                    hasMagnetometerReading = true
                    publishOrientationFromLegacySensors()
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun start() {
        if (rotationVectorSensor != null) {
            sensorManager.registerListener(
                sensorEventListener,
                rotationVectorSensor,
                SensorManager.SENSOR_DELAY_GAME,
            )
        } else {
            accelerometerSensor?.let {
                sensorManager.registerListener(
                    sensorEventListener,
                    it,
                    SensorManager.SENSOR_DELAY_GAME,
                )
            }
            magneticFieldSensor?.let {
                sensorManager.registerListener(
                    sensorEventListener,
                    it,
                    SensorManager.SENSOR_DELAY_GAME,
                )
            }
        }
    }

    fun stop() {
        sensorManager.unregisterListener(sensorEventListener)
    }

    private fun publishOrientationFromLegacySensors() {
        if (rotationVectorSensor != null || !hasAccelerometerReading || !hasMagnetometerReading) {
            return
        }

        if (!SensorManager.getRotationMatrix(
                rotationMatrix,
                null,
                accelerometerReading,
                magnetometerReading,
            )
        ) {
            return
        }

        publishOrientation()
    }

    private fun publishOrientation() {
        val xAxis: Int
        val yAxis: Int
        when (displayRotation()) {
            Surface.ROTATION_90 -> {
                xAxis = SensorManager.AXIS_Y
                yAxis = SensorManager.AXIS_MINUS_X
            }

            Surface.ROTATION_180 -> {
                xAxis = SensorManager.AXIS_MINUS_X
                yAxis = SensorManager.AXIS_MINUS_Z
            }

            Surface.ROTATION_270 -> {
                xAxis = SensorManager.AXIS_MINUS_Y
                yAxis = SensorManager.AXIS_X
            }

            else -> {
                xAxis = SensorManager.AXIS_X
                yAxis = SensorManager.AXIS_Z
            }
        }

        if (!SensorManager.remapCoordinateSystem(rotationMatrix, xAxis, yAxis, remappedMatrix)) {
            return
        }

        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
        val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        onOrientationChanged(pitch, roll)
    }
}
