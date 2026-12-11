package com.macwap.screenrecorder.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class CountdownOverlay(context: Context) {
  private val wm = context.getSystemService(WindowManager::class.java)
  private val params = overlayParams(
    WindowManager.LayoutParams.MATCH_PARENT,
    WindowManager.LayoutParams.MATCH_PARENT,
    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
  ).apply { gravity = Gravity.CENTER }

  private val text = TextView(context).apply {
    gravity = Gravity.CENTER
    textSize = 120f
    typeface = Typeface.DEFAULT_BOLD
    setTextColor(Color.WHITE)
    setShadowLayer(24f, 0f, 0f, Color.BLACK)
    setBackgroundColor(Color.parseColor("#55000000"))
  }
  private var showing = false

  fun show() {
    if (showing) return
    runCatching { wm.addView(text, params) }.onSuccess { showing = true }
  }

  fun setNumber(n: Int) {
    text.text = n.toString()
  }

  fun remove() {
    if (!showing) return
    runCatching { wm.removeView(text) }
    showing = false
  }
}
