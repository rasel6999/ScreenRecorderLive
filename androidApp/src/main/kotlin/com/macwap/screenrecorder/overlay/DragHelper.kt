package com.macwap.screenrecorder.overlay

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.abs

/** Lets an overlay window be dragged around; a short tap calls [onTap]. */
@SuppressLint("ClickableViewAccessibility")
internal fun View.makeDraggable(
  windowManager: WindowManager,
  params: WindowManager.LayoutParams,
  window: View? = null,
  onTap: () -> Unit,
) {
  val slop = ViewConfiguration.get(context).scaledTouchSlop
  var downX = 0f
  var downY = 0f
  var startX = 0
  var startY = 0
  var moved = false
  setOnTouchListener { view, event ->
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        downX = event.rawX
        downY = event.rawY
        startX = params.x
        startY = params.y
        moved = false
      }
      MotionEvent.ACTION_MOVE -> {
        val dx = event.rawX - downX
        val dy = event.rawY - downY
        if (!moved && (abs(dx) > slop || abs(dy) > slop)) moved = true
        if (moved) {
          params.x = (startX + dx).toInt()
          params.y = (startY + dy).toInt()
          runCatching { windowManager.updateViewLayout(window ?: view, params) }
        }
      }
      MotionEvent.ACTION_UP -> if (!moved) onTap()
    }
    true
  }
}
