package com.example.airmouse.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.airmouse.filter.OneEuroFilter
import kotlin.math.abs

class GyroSensorProcessor(
    context: Context,
    private val onCursorDelta: (dx: Int, dy: Int) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gyroscope: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val filterPitch = OneEuroFilter(minCutoff = 1.2, beta = 0.03)
    private val filterYaw = OneEuroFilter(minCutoff = 1.2, beta = 0.03)

    private var lastTimestampNs: Long = 0L

    var sensitivity: Double = 1400.0
    var deadzoneRadPerSec: Double = 0.015
    var isPaused: Boolean = false

    private var accX = 0.0
    private var accY = 0.0

    fun isAvailable(): Boolean = gyroscope != null

    fun start() {
        gyroscope?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        resetState()
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    fun resetState() {
        lastTimestampNs = 0L
        accX = 0.0
        accY = 0.0
        filterPitch.reset()
        filterYaw.reset()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_GYROSCOPE || isPaused) return

        val rawPitch = event.values[0].toDouble()
        val rawYaw = event.values[1].toDouble()

        if (lastTimestampNs == 0L) {
            lastTimestampNs = event.timestamp
            return
        }

        val dt = (event.timestamp - lastTimestampNs) / 1_000_000_000.0
        lastTimestampNs = event.timestamp
        if (dt <= 0.0 || dt > 0.5) return

        val filteredPitch = filterPitch.filter(rawPitch, event.timestamp)
        val filteredYaw = filterYaw.filter(rawYaw, event.timestamp)

        val pitch = if (abs(filteredPitch) < deadzoneRadPerSec) 0.0 else filteredPitch
        val yaw = if (abs(filteredYaw) < deadzoneRadPerSec) 0.0 else filteredYaw

        val deltaAngleX = yaw * dt
        val deltaAngleY = pitch * dt

        accX += deltaAngleX * sensitivity
        accY += -deltaAngleY * sensitivity

        val dx = accX.toInt()
        val dy = accY.toInt()

        if (dx != 0 || dy != 0) {
            accX -= dx
            accY -= dy
            onCursorDelta(dx, dy)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}