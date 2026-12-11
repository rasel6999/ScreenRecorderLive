package com.macwap.screenrecorder.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

internal fun overlayParams(width: Int, height: Int, extraFlags: Int = 0): WindowManager.LayoutParams =
  WindowManager.LayoutParams(
    width,
    height,
    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
      WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
      extraFlags,
    PixelFormat.TRANSLUCENT,
  ).apply { gravity = Gravity.TOP or Gravity.START }
