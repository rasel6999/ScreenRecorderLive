package com.macwap.screenrecorder.service

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.provider.MediaStore
import android.util.Log
import com.pedro.library.view.GlStreamInterface
import com.pedro.library.view.TakePhotoCallback
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Screenshots and short GIFs taken from the frames being recorded, so they match the video.
 * Results go to Pictures/ScreenRecorderLive.
 */
class ScreenGrab(
  private val context: Context,
  private val main: Handler,
  private val gl: () -> GlStreamInterface?,
  private val rotation: Int,
  private val hideBubble: (Boolean) -> Unit,
  private val onDone: (String) -> Unit,
) {
  private val worker = Executors.newSingleThreadExecutor()

  var gifRunning = false
    private set

  fun screenshot() {
    val g = gl() ?: return onDone("Start a recording first")
    hideBubble(true)
    // Give the screen a moment to redraw without the bubble.
    main.postDelayed({
      runCatching {
        g.takePhoto(TakePhotoCallback { bmp ->
          main.post { hideBubble(false) }
          worker.execute {
            val ok = runCatching {
              val img = rotate(bmp)
              save("SRL_${stamp()}.png", "image/png") { out -> img.compress(Bitmap.CompressFormat.PNG, 100, out) }
              if (img !== bmp) img.recycle()
              bmp.recycle()
            }.isSuccess
            main.post { onDone(if (ok) "Screenshot saved in Pictures" else "Could not save the screenshot") }
          }
        })
      }.onFailure {
        hideBubble(false)
        onDone("Could not take a screenshot")
      }
    }, 180)
  }

  /** Records about [seconds] seconds at [fps] frames a second into an animated GIF. */
  fun gif(seconds: Int = 5, fps: Int = 8, targetWidth: Int = 320) {
    if (gifRunning) return onDone("A GIF is already being made")
    val g = gl() ?: return onDone("Start a recording first")
    gifRunning = true
    val total = seconds * fps
    val delay = 1000L / fps
    val bytes = java.io.ByteArrayOutputStream()
    var encoder: GifEncoder? = null
    var captured = 0
    var failed = false
    onDone("Making a $seconds second GIF…")
    hideBubble(true)

    fun finish() {
      worker.execute {
        val ok = !failed && runCatching {
          encoder?.finish()
          save("SRL_${stamp()}.gif", "image/gif") { out -> bytes.writeTo(out) }
        }.isSuccess && encoder != null
        main.post {
          gifRunning = false
          onDone(if (ok) "GIF saved in Pictures" else "Could not make the GIF")
        }
      }
    }

    val step = object : Runnable {
      override fun run() {
        if (captured >= total || failed) {
          hideBubble(false)
          // Let the last frames reach the worker first.
          main.postDelayed({ finish() }, 400)
          return
        }
        val start = android.os.SystemClock.elapsedRealtime()
        val sent = runCatching {
          g.takePhoto(TakePhotoCallback { bmp ->
            // Scale on the GL thread so only a small frame waits in the queue.
            val small = runCatching { scaled(rotate(bmp, recycleSource = true), targetWidth) }.getOrNull()
            worker.execute {
              if (small == null) {
                failed = true
                return@execute
              }
              runCatching {
                val enc = encoder ?: GifEncoder(bytes, small.width, small.height, delay.toInt()).also {
                  it.start()
                  encoder = it
                }
                enc.addFrame(small)
              }.onFailure {
                Log.w("ScreenGrab", "GIF frame", it)
                failed = true
              }
              small.recycle()
            }
          })
        }.isSuccess
        if (!sent) failed = true
        captured++
        val spent = android.os.SystemClock.elapsedRealtime() - start
        main.postDelayed(this, (delay - spent).coerceAtLeast(10))
      }
    }
    main.postDelayed(step, 300)
  }

  fun release() {
    worker.shutdown()
  }

  private fun rotate(src: Bitmap, recycleSource: Boolean = false): Bitmap {
    if (rotation % 360 == 0) return src
    val m = Matrix().apply { postRotate(rotation.toFloat()) }
    val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    if (recycleSource && out !== src) src.recycle()
    return out
  }

  private fun scaled(src: Bitmap, width: Int): Bitmap {
    if (src.width <= width) return src
    val h = (src.height * width.toFloat() / src.width).toInt().coerceAtLeast(1)
    val out = Bitmap.createScaledBitmap(src, width, h, true)
    if (out !== src) src.recycle()
    return out
  }

  private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

  private fun save(name: String, mime: String, write: (OutputStream) -> Unit): Uri {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, name)
      put(MediaStore.Images.Media.MIME_TYPE, mime)
      put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/${VideoSaver.FOLDER}")
      put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
      ?: throw IllegalStateException("No gallery")
    try {
      resolver.openOutputStream(uri)?.use(write) ?: throw IllegalStateException("No stream")
      values.clear()
      values.put(MediaStore.Images.Media.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      return uri
    } catch (e: Exception) {
      resolver.delete(uri, null, null)
      throw e
    }
  }
}
