package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class LevelState(
    val rollDegrees: Float = 0f,     // 0° = perfectly level horizon
    val isLevel: Boolean = true,     // within ±1.2°
    val pitchDegrees: Float = 0f,    // tilt relative to upright vertical
    val hasSensor: Boolean = false,
)

/**
 * Monitors device roll angle via the hardware accelerometer and remaps axes
 * according to the current Display rotation via DisplayManager (safe across API 24-37+).
 */
class HorizonLevelMonitor(
    private val context: Context,
    private val onLevelChanged: (LevelState) -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var smoothedRoll = 0f
    private var smoothedPitch = 0f
    private var initialized = false
    private var lastEmitMs = 0L

    fun start() {
        val sensor = accelerometer
        if (sensor == null || sensorManager == null) {
            onLevelChanged(LevelState(hasSensor = false))
            return
        }
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val now = System.currentTimeMillis()
        if (now - lastEmitMs < 40L) return

        val rawX = event.values[0]
        val rawY = event.values[1]
        val rawZ = event.values[2]

        val rotation = displayManager
            ?.getDisplay(Display.DEFAULT_DISPLAY)
            ?.rotation ?: Surface.ROTATION_0

        // Remap accelerometer vector into current screen orientation
        val (gx, gy) = when (rotation) {
            Surface.ROTATION_90 -> -rawY to rawX
            Surface.ROTATION_180 -> -rawX to -rawY
            Surface.ROTATION_270 -> rawY to -rawX
            else -> rawX to rawY
        }

        val planarMag = sqrt(gx * gx + gy * gy)
        // If phone is nearly flat looking straight down/up, freeze roll gently
        val roll = if (planarMag < 2.2f) {
            smoothedRoll
        } else {
            Math.toDegrees(atan2(gx.toDouble(), gy.toDouble())).toFloat().coerceIn(-45f, 45f)
        }

        val pitch = Math.toDegrees(
            atan2(rawZ.toDouble(), sqrt((rawX * rawX + rawY * rawY).toDouble()))
        ).toFloat()

        if (!initialized) {
            smoothedRoll = roll
            smoothedPitch = pitch
            initialized = true
        } else {
            val alpha = 0.22f
            smoothedRoll += (roll - smoothedRoll) * alpha
            smoothedPitch += (pitch - smoothedPitch) * alpha
        }

        lastEmitMs = now
        val isLevel = abs(smoothedRoll) <= 1.4f
        onLevelChanged(
            LevelState(
                rollDegrees = smoothedRoll,
                isLevel = isLevel,
                pitchDegrees = smoothedPitch,
                hasSensor = true,
            )
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
