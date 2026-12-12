package com.macwap.screenrecorder.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.util.Size
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.macwap.screenrecorder.model.FacecamBackground
import com.macwap.screenrecorder.model.FacecamShape
import com.macwap.screenrecorder.model.FacecamSize
import com.macwap.screenrecorder.model.RecorderSettings
import java.nio.ByteOrder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Front camera window drawn over other apps. Screen capture records whatever is on screen,
 * so the window ends up in the video and the live stream. Drag it anywhere; tap to change size.
 *
 * With a background other than Default, frames go through ML Kit selfie segmentation and the
 * person is drawn over a blurred, coloured, gradient or fully transparent background.
 */
class FacecamWindow(
  private val context: Context,
  private val owner: LifecycleOwner,
  settings: RecorderSettings,
) {
  private val wm = context.getSystemService(WindowManager::class.java)
  private val bgMode = settings.facecamBackground
  private val shape = settings.facecamShape
  private val mirror = settings.facecamMirror
  private val border = settings.facecamBorder && bgMode != FacecamBackground.REMOVE
  private val bgColor = settings.facecamColor.toInt()
  private val bgImage: Bitmap? =
    if (bgMode == FacecamBackground.IMAGE) loadBackgroundImage(settings.facecamImage) else null
  private var size = settings.facecamSize

  private val params = overlayParams(widthFor(size), heightFor(size)).apply {
    x = context.dp(16)
    y = context.dp(320)
  }

  private val previewView: PreviewView? =
    if (bgMode == FacecamBackground.NONE) {
      PreviewView(context).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FILL_CENTER
      }
    } else {
      null
    }

  private val segmentedView: FrameView? = if (bgMode == FacecamBackground.NONE) null else FrameView(context)

  private val frame = FrameLayout(context).apply {
    if (bgMode != FacecamBackground.REMOVE) {
      outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
          val w = view.width
          val h = view.height
          when (shape) {
            FacecamShape.CIRCLE -> outline.setOval(0, 0, w, h)
            FacecamShape.ROUNDED -> outline.setRoundRect(0, 0, w, h, context.dp(22).toFloat())
            FacecamShape.SQUARE -> outline.setRoundRect(0, 0, w, h, context.dp(4).toFloat())
          }
        }
      }
      clipToOutline = true
      setBackgroundColor(Color.BLACK)
    }
    if (border) {
      val ring = GradientDrawable()
      if (shape == FacecamShape.CIRCLE) {
        ring.shape = GradientDrawable.OVAL
      } else {
        ring.shape = GradientDrawable.RECTANGLE
        ring.cornerRadius = context.dp(if (shape == FacecamShape.ROUNDED) 22 else 4).toFloat()
      }
      ring.setColor(Color.TRANSPARENT)
      ring.setStroke(context.dp(3), Color.WHITE)
      foreground = ring
    }
    val content: View = previewView ?: segmentedView!!
    addView(content, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
  }

  private var provider: ProcessCameraProvider? = null
  private var analysisExecutor: ExecutorService? = null
  private var segmenter: Segmenter? = null

  @Volatile
  var isShowing = false
    private set

  fun show() {
    if (isShowing) return
    frame.makeDraggable(wm, params) { cycleSize() }
    if (runCatching { wm.addView(frame, params) }.isFailure) return
    isShowing = true
    val future = ProcessCameraProvider.getInstance(context)
    future.addListener({
      val p = runCatching { future.get() }.getOrNull() ?: return@addListener
      if (!isShowing) return@addListener
      provider = p
      try {
        val front = p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        p.unbindAll()
        val pv = previewView
        if (pv != null) {
          // The preview mirrors the front camera by itself; flip it back when mirroring is off.
          pv.scaleX = if (front && !mirror) -1f else 1f
          val preview = Preview.Builder().build()
          preview.setSurfaceProvider(pv.surfaceProvider)
          p.bindToLifecycle(owner, selector, preview)
        } else {
          p.bindToLifecycle(owner, selector, buildAnalysis(front && mirror))
        }
      } catch (e: Exception) {
        Log.e(TAG, "Camera bind failed", e)
      }
    }, ContextCompat.getMainExecutor(context))
  }

  private fun buildAnalysis(flip: Boolean): ImageAnalysis {
    val executor = Executors.newSingleThreadExecutor()
    analysisExecutor = executor
    val seg = Segmentation.getClient(
      SelfieSegmenterOptions.Builder()
        .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
        .build(),
    )
    segmenter = seg
    val compositor = Compositor(bgMode, bgColor, bgImage)
    val analysis = ImageAnalysis.Builder()
      .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
      .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
      .setResolutionSelector(
        ResolutionSelector.Builder()
          .setResolutionStrategy(
            ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
          )
          .build(),
      )
      .build()
    analysis.setAnalyzer(executor) { proxy -> process(proxy, flip, seg, compositor) }
    return analysis
  }

  private fun process(proxy: ImageProxy, flip: Boolean, seg: Segmenter, compositor: Compositor) {
    val upright: Bitmap? = try {
      val raw = proxy.toBitmap()
      val rotation = proxy.imageInfo.rotationDegrees
      val m = Matrix()
      if (rotation != 0) m.postRotate(rotation.toFloat())
      if (flip) m.postScale(-1f, 1f)
      if (m.isIdentity) {
        raw
      } else {
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also { if (it !== raw) raw.recycle() }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Frame convert failed", e)
      null
    } finally {
      proxy.close()
    }
    if (upright == null) return
    if (!isShowing) {
      upright.recycle()
      return
    }
    try {
      val mask = Tasks.await(seg.process(InputImage.fromBitmap(upright, 0)))
      // compose copies the pixels into its own output bitmaps, so the camera frame can go.
      val out = compositor.compose(upright, mask)
      val view = segmentedView ?: return
      view.post { if (isShowing) view.setFrame(out) }
    } catch (e: Exception) {
      Log.w(TAG, "Segmentation failed", e)
    } finally {
      upright.recycle()
    }
  }

  private fun cycleSize() {
    size = FacecamSize.entries[(size.ordinal + 1) % FacecamSize.entries.size]
    params.width = widthFor(size)
    params.height = heightFor(size)
    runCatching { wm.updateViewLayout(frame, params) }
    frame.invalidateOutline()
  }

  private fun widthFor(s: FacecamSize): Int = context.dp(s.dp)

  private fun heightFor(s: FacecamSize): Int =
    if (shape == FacecamShape.ROUNDED) context.dp(s.dp * 4 / 3) else context.dp(s.dp)

  fun remove() {
    if (!isShowing) return
    isShowing = false
    runCatching { provider?.unbindAll() }
    runCatching { wm.removeView(frame) }
    analysisExecutor?.shutdown()
    analysisExecutor = null
    runCatching { segmenter?.close() }
    segmenter = null
  }

  private companion object {
    const val TAG = "FacecamWindow"
  }
}

/** Draws the latest composited frame, centre-cropped to fill the window. */
private class FrameView(context: Context) : View(context) {
  private var bitmap: Bitmap? = null
  private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
  private val src = Rect()
  private val dst = RectF()

  fun setFrame(b: Bitmap) {
    bitmap = b
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    val b = bitmap ?: return
    val vw = width.toFloat()
    val vh = height.toFloat()
    if (vw <= 0 || vh <= 0) return
    val scale = maxOf(vw / b.width, vh / b.height)
    val cw = (vw / scale).toInt().coerceIn(1, b.width)
    val ch = (vh / scale).toInt().coerceIn(1, b.height)
    val left = (b.width - cw) / 2
    val top = (b.height - ch) / 2
    src.set(left, top, left + cw, top + ch)
    dst.set(0f, 0f, vw, vh)
    canvas.drawBitmap(b, src, dst, paint)
  }
}

/** Mixes the camera frame with a background using the person mask as alpha. */
/** Reads the picked background picture at a size that is plenty for the small facecam. */
private fun loadBackgroundImage(path: String): Bitmap? {
  if (path.isBlank()) return null
  return runCatching {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 640 && bounds.outHeight / (sample * 2) >= 640) sample *= 2
    android.graphics.BitmapFactory.decodeFile(path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
  }.getOrNull()
}

private class Compositor(
  private val mode: FacecamBackground,
  private val color: Int,
  private val image: Bitmap?,
) {
  private var fg = IntArray(0)
  private var bg = IntArray(0)
  private var gradient: IntArray? = null
  private var gradientW = 0
  private var gradientH = 0

  // A few output bitmaps in turn, so the view never draws one while it is being written.
  private val outputs = arrayOfNulls<Bitmap>(3)
  private var next = 0

  fun compose(frame: Bitmap, mask: SegmentationMask): Bitmap {
    val w = frame.width
    val h = frame.height
    val n = w * h
    if (fg.size != n) {
      fg = IntArray(n)
      bg = IntArray(n)
    }
    frame.getPixels(fg, 0, w, 0, 0, w, h)
    fillBackground(frame, w, h)

    val buf = mask.buffer
    buf.order(ByteOrder.nativeOrder())
    buf.rewind()
    val floats = buf.asFloatBuffer()
    val mw = mask.width
    val mh = mask.height
    val sameSize = mw == w && mh == h
    for (y in 0 until h) {
      val my = if (sameSize) y else (y * mh / h).coerceAtMost(mh - 1)
      for (x in 0 until w) {
        val i = y * w + x
        val mx = if (sameSize) x else (x * mw / w).coerceAtMost(mw - 1)
        val conf = floats.get(my * mw + mx)
        // Soft edge between 0.35 and 0.75 confidence.
        val a = ((conf - 0.35f) / 0.4f).coerceIn(0f, 1f)
        val f = fg[i]
        if (mode == FacecamBackground.REMOVE) {
          val alpha = (a * 255).toInt()
          fg[i] = (alpha shl 24) or (f and 0x00FFFFFF)
        } else {
          val b = bg[i]
          val ia = 1f - a
          val r = (((f shr 16) and 0xFF) * a + ((b shr 16) and 0xFF) * ia).toInt()
          val g = (((f shr 8) and 0xFF) * a + ((b shr 8) and 0xFF) * ia).toInt()
          val bl = ((f and 0xFF) * a + (b and 0xFF) * ia).toInt()
          fg[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
      }
    }
    var out = outputs[next]
    if (out == null || out.width != w || out.height != h) {
      out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      outputs[next] = out
    }
    out.setPixels(fg, 0, w, 0, 0, w, h)
    next = (next + 1) % outputs.size
    return out
  }

  private fun fillBackground(frame: Bitmap, w: Int, h: Int) {
    when (mode) {
      FacecamBackground.BLUR -> {
        val small = Bitmap.createScaledBitmap(frame, (w / 12).coerceAtLeast(1), (h / 12).coerceAtLeast(1), true)
        val smaller = Bitmap.createScaledBitmap(small, (w / 24).coerceAtLeast(1), (h / 24).coerceAtLeast(1), true)
        val blurred = Bitmap.createScaledBitmap(smaller, w, h, true)
        blurred.getPixels(bg, 0, w, 0, 0, w, h)
        small.recycle()
        smaller.recycle()
        blurred.recycle()
      }
      FacecamBackground.COLOR -> bg.fill(color or 0xFF000000.toInt())
      FacecamBackground.GRADIENT, FacecamBackground.IMAGE -> {
        var px = gradient
        if (px == null || gradientW != w || gradientH != h) {
          val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
          val c = Canvas(b)
          val p = Paint(Paint.FILTER_BITMAP_FLAG)
          val img = image
          if (mode == FacecamBackground.IMAGE && img != null) {
            // Centre crop the picture to the frame.
            val scale = maxOf(w.toFloat() / img.width, h.toFloat() / img.height)
            val sw = (w / scale).toInt().coerceIn(1, img.width)
            val sh = (h / scale).toInt().coerceIn(1, img.height)
            val sx = (img.width - sw) / 2
            val sy = (img.height - sh) / 2
            c.drawBitmap(img, android.graphics.Rect(sx, sy, sx + sw, sy + sh), android.graphics.Rect(0, 0, w, h), p)
          } else {
            p.shader = LinearGradient(
              0f, 0f, w.toFloat(), h.toFloat(),
              intArrayOf(0xFFFF5F6D.toInt(), 0xFF8E2DE2.toInt(), 0xFF4A00E0.toInt()),
              null,
              Shader.TileMode.CLAMP,
            )
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
          }
          px = IntArray(w * h)
          b.getPixels(px, 0, w, 0, 0, w, h)
          b.recycle()
          gradient = px
          gradientW = w
          gradientH = h
        }
        px.copyInto(bg)
      }
      else -> Unit
    }
  }
}
