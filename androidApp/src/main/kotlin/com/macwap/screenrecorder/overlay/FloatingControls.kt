package com.macwap.screenrecorder.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.macwap.screenrecorder.R

/** Small draggable bubble with timer; tap it to show pause, stop and facecam buttons. */
class FloatingControls(private val context: Context, private val listener: Listener) {

  interface Listener {
    fun onPauseResume()
    fun onStop()
    fun onToggleFacecam()
  }

  private val wm = context.getSystemService(WindowManager::class.java)
  private val params = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
    .apply {
      x = context.dp(8)
      y = context.dp(180)
    }

  private val dot = View(context).apply {
    background = GradientDrawable().apply {
      shape = GradientDrawable.OVAL
      setColor(Color.parseColor("#E53935"))
    }
  }

  private val time = TextView(context).apply {
    setTextColor(Color.WHITE)
    textSize = 14f
    typeface = Typeface.DEFAULT_BOLD
    text = "00:00"
  }

  private val pauseButton = iconButton(R.drawable.ic_pause) { listener.onPauseResume() }
  private val stopButton = iconButton(R.drawable.ic_stop) { listener.onStop() }
  private val cameraButton = iconButton(R.drawable.ic_camera) { listener.onToggleFacecam() }

  private val actions = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    visibility = View.GONE
    addView(pauseButton)
    addView(cameraButton)
    addView(stopButton)
  }

  private val root = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    background = GradientDrawable().apply {
      cornerRadius = context.dp(24).toFloat()
      setColor(Color.parseColor("#CC1E1E2A"))
    }
    setPadding(context.dp(10), context.dp(6), context.dp(10), context.dp(6))
    addView(dot, LinearLayout.LayoutParams(context.dp(12), context.dp(12)))
    addView(time, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      marginStart = context.dp(8)
    })
    addView(actions)
  }

  private var showing = false

  fun show(allowPause: Boolean, allowCamera: Boolean) {
    if (showing) return
    pauseButton.visibility = if (allowPause) View.VISIBLE else View.GONE
    cameraButton.visibility = if (allowCamera) View.VISIBLE else View.GONE
    root.makeDraggable(wm, params) {
      actions.visibility = if (actions.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }
    runCatching { wm.addView(root, params) }.onSuccess { showing = true }
  }

  fun setTime(text: String) {
    time.text = text
  }

  fun setPaused(paused: Boolean) {
    pauseButton.setImageResource(if (paused) R.drawable.ic_play else R.drawable.ic_pause)
    dot.alpha = if (paused) 0.4f else 1f
  }

  fun setLive(live: Boolean) {
    time.setTextColor(if (live) Color.parseColor("#FF8A80") else Color.WHITE)
  }

  fun remove() {
    if (!showing) return
    runCatching { wm.removeView(root) }
    showing = false
  }

  private fun iconButton(icon: Int, onClick: () -> Unit) = ImageButton(context).apply {
    setImageResource(icon)
    setBackgroundColor(Color.TRANSPARENT)
    setPadding(context.dp(10), context.dp(4), context.dp(10), context.dp(4))
    setOnClickListener { onClick() }
  }
}
