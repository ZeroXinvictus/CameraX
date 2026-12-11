package com.camerax.app.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2

class GyroStabilizer(
    context: Context,
    private val onSensorUpdate: (tiltDegrees: Float, isLevel: Boolean, offsetX: Float, offsetY: Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var filteredTilt = 0f
    private var gyroShiftX = 0f
    private var gyroShiftY = 0f
    private var lastGyroTimestamp = 0L
    private var isActive = false

    fun start() {
        if (isActive) return
        isActive = true
        lastGyroTimestamp = 0L
        gyroShiftX = 0f
        gyroShiftY = 0f
        gyroSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        accelSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        if (!isActive) return
        isActive = false
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val rawDeg = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
                filteredTilt = filteredTilt * 0.82f + rawDeg * 0.18f
                val normalized = when {
                    abs(filteredTilt) <= 45f -> filteredTilt
                    filteredTilt > 45f -> filteredTilt - 90f
                    else -> filteredTilt + 90f
                }
                val isLevel = abs(normalized) <= 1.2f
                onSensorUpdate(normalized, isLevel, gyroShiftX, gyroShiftY)
            }
            Sensor.TYPE_GYROSCOPE -> {
                if (lastGyroTimestamp != 0L) {
                    val dt = (event.timestamp - lastGyroTimestamp) / 1_000_000_000f
                    if (dt in 0.0001f..0.1f) {
                        val deltaX = -event.values[1] * dt * 260f
                        val deltaY = event.values[0] * dt * 260f
                        gyroShiftX = ((gyroShiftX + deltaX) * 0.88f).coerceIn(-38f, 38f)
                        gyroShiftY = ((gyroShiftY + deltaY) * 0.88f).coerceIn(-38f, 38f)
                        onSensorUpdate(filteredTilt, abs(filteredTilt) <= 1.2f, gyroShiftX, gyroShiftY)
                    }
                }
                lastGyroTimestamp = event.timestamp
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    }
}
