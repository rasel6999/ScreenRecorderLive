package com.macwap.screenrecorder.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.macwap.screenrecorder.R
import com.macwap.screenrecorder.model.AudioMode

/**
 * Draggable recording pill with a timer. Tap it to open the quick controls:
 * pause or resume, mic on or off, audio source, facecam and stop.
 */
class FloatingControls(private val context: Context, private val listener: Listener) {

  interface Listener {
    fun onPauseResume()
    fun onStop()
    fun onToggleFacecam()
    fun onToggleMic()
    fun onAudioSource(mode: AudioMode)
    fun onScreenshot() {}
    fun onGif() {}
    fun onDraw() {}
    fun onChat() {}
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
      setColor(RED)
    }
  }

  private val time = TextView(context).apply {
    setTextColor(Color.WHITE)
    textSize = 14f
    typeface = Typeface.DEFAULT_BOLD
    text = "00:00"
  }

  private val pauseButton = iconButton(R.drawable.ic_pause, "Pause") { listener.onPauseResume() }
  private val micButton = iconButton(R.drawable.ic_mic, "Microphone") { listener.onToggleMic() }
  private val audioButton = iconButton(R.drawable.ic_volume, "Audio source") { toggleAudioMenu() }
  private val cameraButton = iconButton(R.drawable.ic_camera, "Facecam") { listener.onToggleFacecam() }
  private val moreButton = iconButton(R.drawable.ic_more, "More tools") { toggleMoreMenu() }
  private val stopButton = iconButton(R.drawable.ic_stop, "Stop", tint = RED) { listener.onStop() }

  private val actions = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    visibility = View.GONE
    addView(divider())
    addView(pauseButton)
    addView(micButton)
    addView(audioButton)
    addView(cameraButton)
    addView(moreButton)
    addView(stopButton)
  }

  private val audioMenu = LinearLayout(context).apply {
    orientation = LinearLayout.VERTICAL
    visibility = View.GONE
    setPadding(0, context.dp(4), 0, context.dp(6))
  }

  private val moreMenu = LinearLayout(context).apply {
    orientation = LinearLayout.VERTICAL
    visibility = View.GONE
    setPadding(0, context.dp(4), 0, context.dp(6))
  }

  private val chatRow = menuRow("Live chat on screen") { listener.onChat() }

  private fun menuRow(label: String, onClick: () -> Unit) = TextView(context).apply {
    text = label
    textSize = 14f
    setTextColor(Color.WHITE)
    setPadding(context.dp(16), context.dp(10), context.dp(16), context.dp(10))
    setOnClickListener {
      moreMenu.visibility = View.GONE
      onClick()
    }
  }

  private val audioRows: Map<AudioMode, TextView> = AudioMode.entries.associateWith { mode ->
    TextView(context).apply {
      text = mode.label
      textSize = 14f
      setTextColor(Color.WHITE)
      setPadding(context.dp(16), context.dp(10), context.dp(16), context.dp(10))
      setOnClickListener {
        audioMenu.visibility = View.GONE
        listener.onAudioSource(mode)
      }
    }
  }

  private val pill = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(context.dp(12), context.dp(6), context.dp(6), context.dp(6))
    addView(dot, LinearLayout.LayoutParams(context.dp(12), context.dp(12)))
    addView(
      time,
      LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        marginStart = context.dp(8)
        marginEnd = context.dp(6)
      },
    )
    addView(actions)
  }

  private val root = LinearLayout(context).apply {
    orientation = LinearLayout.VERTICAL
    background = GradientDrawable().apply {
      cornerRadius = context.dp(26).toFloat()
      setColor(Color.parseColor("#E6121218"))
      setStroke(context.dp(1), Color.parseColor("#33FFFFFF"))
    }
    addView(pill)
    addView(audioMenu)
    addView(moreMenu)
  }

  private var showing = false

  init {
    audioMenu.addView(TextView(context).apply {
      text = "Audio source"
      textSize = 12f
      setTextColor(Color.parseColor("#B3FFFFFF"))
      setPadding(context.dp(16), context.dp(4), context.dp(16), context.dp(4))
    })
    audioRows.values.forEach { audioMenu.addView(it) }
    moreMenu.addView(menuRow("Take screenshot") { listener.onScreenshot() })
    moreMenu.addView(menuRow("Make GIF (5 seconds)") { listener.onGif() })
    moreMenu.addView(menuRow("Draw on screen") { listener.onDraw() })
    moreMenu.addView(chatRow)
  }

  /** Hides the bubble for a moment, for example while a screenshot is taken. */
  fun setHidden(hidden: Boolean) {
    root.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
  }

  fun setChatAvailable(available: Boolean) {
    chatRow.visibility = if (available) View.VISIBLE else View.GONE
  }

  fun show(allowPause: Boolean, allowCamera: Boolean, allowAudio: Boolean, audio: AudioMode) {
    if (showing) return
    pauseButton.visibility = if (allowPause) View.VISIBLE else View.GONE
    cameraButton.visibility = if (allowCamera) View.VISIBLE else View.GONE
    audioButton.visibility = if (allowAudio) View.VISIBLE else View.GONE
    setAudio(audio, muted = false)
    root.makeDraggable(wm, params) {
      val open = actions.visibility != View.VISIBLE
      actions.visibility = if (open) View.VISIBLE else View.GONE
      if (!open) {
        audioMenu.visibility = View.GONE
        moreMenu.visibility = View.GONE
      }
    }
    runCatching { wm.addView(root, params) }.onSuccess { showing = true }
  }

  fun setTime(text: String) {
    time.text = text
  }

  fun setPaused(paused: Boolean) {
    pauseButton.setImageResource(if (paused) R.drawable.ic_play else R.drawable.ic_pause)
    pauseButton.contentDescription = if (paused) "Resume" else "Pause"
    dot.alpha = if (paused) 0.35f else 1f
    time.alpha = if (paused) 0.6f else 1f
  }

  fun setLive(live: Boolean) {
    time.setTextColor(if (live) Color.parseColor("#FF8A80") else Color.WHITE)
  }

  fun setAudio(mode: AudioMode, muted: Boolean) {
    val usesMic = mode == AudioMode.MIC || mode == AudioMode.MIX
    micButton.visibility = if (usesMic) View.VISIBLE else View.GONE
    micButton.setImageResource(if (muted) R.drawable.ic_mic_off else R.drawable.ic_mic)
    micButton.setColorFilter(if (muted) RED else Color.WHITE)
    audioButton.setImageResource(if (mode == AudioMode.NONE) R.drawable.ic_volume_off else R.drawable.ic_volume)
    audioRows.forEach { (m, row) ->
      row.setTextColor(if (m == mode) Color.parseColor("#FF6E6E") else Color.WHITE)
      row.typeface = if (m == mode) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
  }

  fun setCamera(on: Boolean) {
    cameraButton.alpha = if (on) 1f else 0.45f
  }

  fun remove() {
    if (!showing) return
    runCatching { wm.removeView(root) }
    showing = false
  }

  private fun toggleAudioMenu() {
    moreMenu.visibility = View.GONE
    audioMenu.visibility = if (audioMenu.visibility == View.VISIBLE) View.GONE else View.VISIBLE
  }

  private fun toggleMoreMenu() {
    audioMenu.visibility = View.GONE
    moreMenu.visibility = if (moreMenu.visibility == View.VISIBLE) View.GONE else View.VISIBLE
  }

  private fun divider() = View(context).apply {
    setBackgroundColor(Color.parseColor("#33FFFFFF"))
    layoutParams = LinearLayout.LayoutParams(context.dp(1), context.dp(22)).apply {
      marginEnd = context.dp(4)
    }
  }

  private fun iconButton(icon: Int, label: String, tint: Int = Color.WHITE, onClick: () -> Unit) =
    ImageButton(context).apply {
      setImageResource(icon)
      setColorFilter(tint)
      contentDescription = label
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#1FFFFFFF"))
      }
      layoutParams = LinearLayout.LayoutParams(context.dp(40), context.dp(40)).apply {
        marginStart = context.dp(3)
        marginEnd = context.dp(3)
      }
      setPadding(context.dp(8), context.dp(8), context.dp(8), context.dp(8))
      scaleType = ImageView.ScaleType.FIT_CENTER
      setOnClickListener { onClick() }
    }

  private companion object {
    val RED = Color.parseColor("#FF3B30")
  }
}
