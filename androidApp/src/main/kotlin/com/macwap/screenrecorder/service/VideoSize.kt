package com.macwap.screenrecorder.service

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import com.macwap.screenrecorder.model.RecorderSettings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Encoder sizes are always given as (long side, short side); rotation makes it portrait. */
object VideoSize {

  fun standard(resolution: Int): Pair<Int, Int> = when {
    resolution <= 480 -> 854 to 480
    resolution <= 720 -> 1280 to 720
    resolution <= 1080 -> 1920 to 1080
    else -> 2560 to 1440
  }

  fun candidates(context: Context, settings: RecorderSettings): List<Pair<Int, Int>> {
    val list = mutableListOf<Pair<Int, Int>>()
    if (settings.fullScreenAspect) screenShaped(context, settings.resolution)?.let(list::add)
    list += standard(settings.resolution)
    list += 1280 to 720
    list += 854 to 480
    return list.distinct()
  }

  private fun screenShaped(context: Context, resolution: Int): Pair<Int, Int>? {
    val dm = DisplayMetrics()
    val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY) ?: return null
    @Suppress("DEPRECATION")
    display.getRealMetrics(dm)
    val shortSide = min(dm.widthPixels, dm.heightPixels)
    val longSide = max(dm.widthPixels, dm.heightPixels)
    if (shortSide <= 0) return null
    val short = even(min(resolution, shortSide))
    val long = align16((short.toDouble() * longSide / shortSide).roundToInt())
    return long to short
  }

  private fun even(v: Int) = v - (v % 2)
  private fun align16(v: Int) = ((v + 8) / 16) * 16
}
