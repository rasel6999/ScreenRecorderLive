package com.macwap.screenrecorder.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/** Calls [onShake] after two strong shakes within a second. */
class ShakeDetector(context: Context, private val onShake: () -> Unit) : SensorEventListener {
  private val sm = context.getSystemService(SensorManager::class.java)
  private var lastPeak = 0L
  private var peaks = 0
  private var armedAt = 0L

  fun start(): Boolean {
    val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return false
    // Ignore the first moment, while the phone is still being put down after tapping start.
    armedAt = SystemClock.elapsedRealtime() + 1500
    return sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
  }

  fun stop() {
    runCatching { sm?.unregisterListener(this) }
  }

  override fun onSensorChanged(event: SensorEvent) {
    val now = SystemClock.elapsedRealtime()
    if (now < armedAt) return
    val (x, y, z) = Triple(event.values[0], event.values[1], event.values[2])
    val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
    if (g < 2.6f) return
    if (now - lastPeak < 120) return
    peaks = if (now - lastPeak > 1000) 1 else peaks + 1
    lastPeak = now
    if (peaks >= 2) {
      peaks = 0
      armedAt = now + 2000
      onShake()
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
