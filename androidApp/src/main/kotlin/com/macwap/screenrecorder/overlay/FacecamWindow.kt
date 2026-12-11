package com.macwap.screenrecorder.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

/**
 * Front camera bubble drawn over other apps. Screen capture records whatever is on screen,
 * so the bubble ends up in the video and the live stream.
 */
class FacecamWindow(private val context: Context, private val owner: LifecycleOwner) {
  private val wm = context.getSystemService(WindowManager::class.java)
  private var large = false
  private val params = overlayParams(context.dp(120), context.dp(160)).apply {
    x = context.dp(16)
    y = context.dp(320)
  }

  private val previewView = PreviewView(context).apply {
    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    scaleType = PreviewView.ScaleType.FILL_CENTER
  }

  private val frame = FrameLayout(context).apply {
    background = GradientDrawable().apply {
      cornerRadius = context.dp(18).toFloat()
      setColor(Color.BLACK)
      setStroke(context.dp(2), Color.WHITE)
    }
    outlineProvider = ViewOutlineProvider.BACKGROUND
    clipToOutline = true
    addView(previewView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
  }

  private var provider: ProcessCameraProvider? = null
  var isShowing = false
    private set

  fun show() {
    if (isShowing) return
    frame.makeDraggable(wm, params) { toggleSize() }
    if (runCatching { wm.addView(frame, params) }.isFailure) return
    isShowing = true
    val future = ProcessCameraProvider.getInstance(context)
    future.addListener({
      val p = runCatching { future.get() }.getOrNull() ?: return@addListener
      if (!isShowing) return@addListener
      provider = p
      val preview = Preview.Builder().build()
      preview.setSurfaceProvider(previewView.surfaceProvider)
      try {
        val selector = if (p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
          CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
          CameraSelector.DEFAULT_BACK_CAMERA
        }
        p.unbindAll()
        p.bindToLifecycle(owner, selector, preview)
      } catch (e: Exception) {
        Log.e("FacecamWindow", "Camera bind failed", e)
      }
    }, ContextCompat.getMainExecutor(context))
  }

  private fun toggleSize() {
    large = !large
    params.width = context.dp(if (large) 180 else 120)
    params.height = context.dp(if (large) 240 else 160)
    runCatching { wm.updateViewLayout(frame, params) }
  }

  fun remove() {
    if (!isShowing) return
    isShowing = false
    runCatching { provider?.unbindAll() }
    runCatching { wm.removeView(frame) }
  }
}
