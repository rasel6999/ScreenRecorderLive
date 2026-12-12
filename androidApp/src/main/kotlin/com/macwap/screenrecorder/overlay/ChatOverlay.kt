package com.macwap.screenrecorder.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.macwap.screenrecorder.R

/**
 * Floating YouTube live chat. It loads YouTube's own chat page for the video, so no
 * API key is needed. Drag the title bar to move it.
 */
class ChatOverlay(private val context: Context, private val videoId: String, private val onClosed: () -> Unit) {

  private val wm = context.getSystemService(WindowManager::class.java)
  private val params = overlayParams(context.dp(260), context.dp(340)).apply {
    x = context.dp(12)
    y = context.dp(260)
  }

  private var web: WebView? = null
  private var root: View? = null

  var isShowing = false
    private set

  @SuppressLint("SetJavaScriptEnabled")
  fun show() {
    if (isShowing) return
    val wv = runCatching {
      WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        setBackgroundColor(Color.TRANSPARENT)
        webViewClient = WebViewClient()
        loadUrl("https://www.youtube.com/live_chat?is_popout=1&v=$videoId")
      }
    }.getOrNull() ?: return
    web = wv
    val title = TextView(context).apply {
      text = "Live chat"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.WHITE)
    }
    val close = ImageButton(context).apply {
      setImageResource(R.drawable.ic_close)
      setColorFilter(Color.WHITE)
      background = null
      scaleType = ImageView.ScaleType.FIT_CENTER
      setPadding(context.dp(6), context.dp(6), context.dp(6), context.dp(6))
      contentDescription = "Close chat"
      setOnClickListener { remove() }
    }
    val bar = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(context.dp(12), context.dp(2), context.dp(4), context.dp(2))
      addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      addView(close, LinearLayout.LayoutParams(context.dp(32), context.dp(32)))
    }
    val box = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      clipToOutline = true
      background = GradientDrawable().apply {
        cornerRadius = context.dp(16).toFloat()
        setColor(Color.parseColor("#F0121218"))
        setStroke(context.dp(1), Color.parseColor("#33FFFFFF"))
      }
      addView(bar)
      addView(wv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    }
    bar.makeDraggable(wm, params, window = box) {}
    runCatching { wm.addView(box, params) }.onSuccess {
      isShowing = true
      root = box
    }
  }

  fun remove() {
    if (!isShowing) return
    runCatching { wm.removeView(root) }
    runCatching { web?.destroy() }
    web = null
    root = null
    isShowing = false
    onClosed()
  }
}
