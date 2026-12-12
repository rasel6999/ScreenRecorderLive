package com.macwap.screenrecorder.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Full screen pen layer. While it is open, touches draw instead of reaching the app below.
 * The drawing is part of the screen, so it shows in the recording and the live.
 */
class DrawOverlay(private val context: Context, private val onClosed: () -> Unit) {

  private val wm = context.getSystemService(WindowManager::class.java)
  private val params = overlayParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)

  private class Stroke(val path: Path, val paint: Paint)

  private val colors = listOf("#FF3B30", "#FFD60A", "#30D158", "#0A84FF", "#FFFFFF", "#000000")
  private var penColor = Color.parseColor(colors.first())
  private var penWidth = context.dp(5).toFloat()

  private val canvasView = object : View(context) {
    val strokes = mutableListOf<Stroke>()
    var current: Stroke? = null

    override fun onDraw(canvas: Canvas) {
      strokes.forEach { canvas.drawPath(it.path, it.paint) }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          val p = Path().apply { moveTo(event.x, event.y) }
          val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = penWidth
            this.color = penColor
          }
          current = Stroke(p, paint).also { strokes += it }
        }
        MotionEvent.ACTION_MOVE -> {
          val c = current ?: return true
          for (i in 0 until event.historySize) c.path.lineTo(event.getHistoricalX(i), event.getHistoricalY(i))
          c.path.lineTo(event.x, event.y)
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> current = null
      }
      invalidate()
      return true
    }
  }

  private val swatches = mutableListOf<View>()

  private val toolbar = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(context.dp(10), context.dp(6), context.dp(10), context.dp(6))
    background = GradientDrawable().apply {
      cornerRadius = context.dp(24).toFloat()
      setColor(Color.parseColor("#E6121218"))
      setStroke(context.dp(1), Color.parseColor("#33FFFFFF"))
    }
    colors.forEach { hex ->
      val c = Color.parseColor(hex)
      val sw = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(context.dp(28), context.dp(28)).apply {
          marginStart = context.dp(4)
          marginEnd = context.dp(4)
        }
        setOnClickListener {
          penColor = c
          refreshSwatches()
        }
        tag = c
      }
      swatches += sw
      addView(sw)
    }
    addView(textButton("Thick") {
      penWidth = if (penWidth < context.dp(8)) context.dp(10).toFloat() else context.dp(5).toFloat()
      (it as TextView).text = if (penWidth > context.dp(8)) "Thin" else "Thick"
    })
    addView(textButton("Undo") {
      canvasView.strokes.removeLastOrNull()
      canvasView.invalidate()
    })
    addView(textButton("Clear") {
      canvasView.strokes.clear()
      canvasView.invalidate()
    })
    addView(textButton("Done", bold = true) { remove() })
  }

  private val root = FrameLayout(context).apply {
    addView(canvasView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    addView(
      toolbar,
      FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        topMargin = context.dp(40)
      },
    )
  }

  var isShowing = false
    private set

  fun show() {
    if (isShowing) return
    refreshSwatches()
    runCatching { wm.addView(root, params) }.onSuccess { isShowing = true }
  }

  fun remove() {
    if (!isShowing) return
    runCatching { wm.removeView(root) }
    isShowing = false
    onClosed()
  }

  private fun refreshSwatches() {
    swatches.forEach { sw ->
      val c = sw.tag as Int
      sw.background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(c)
        val picked = c == penColor
        setStroke(context.dp(if (picked) 3 else 1), if (picked) Color.WHITE else Color.parseColor("#55FFFFFF"))
      }
    }
  }

  private fun textButton(label: String, bold: Boolean = false, onClick: (View) -> Unit) = TextView(context).apply {
    text = label
    textSize = 13f
    setTextColor(if (bold) Color.parseColor("#FF6E6E") else Color.WHITE)
    typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    setPadding(context.dp(10), context.dp(8), context.dp(10), context.dp(8))
    setOnClickListener(onClick)
  }
}
