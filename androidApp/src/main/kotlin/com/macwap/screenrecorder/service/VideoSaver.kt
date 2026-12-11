package com.macwap.screenrecorder.service

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object VideoSaver {
  const val FOLDER = "ScreenRecorderLive"
  private const val TAG = "VideoSaver"

  private fun publicDir(): File =
    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), FOLDER)

  /**
   * Android 11+ lets apps write their own videos straight into Movies/, so the file is
   * created there. Android 10 records into the app folder first and copies on save.
   */
  fun newRecordingFile(context: Context): File {
    val name = "SRL_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val dir = publicDir()
      if (dir.isDirectory || dir.mkdirs()) return File(dir, name)
    }
    val appDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), FOLDER)
    appDir.mkdirs()
    return File(appDir, name)
  }

  /** Makes the video visible in the gallery and returns its content Uri. */
  fun publish(context: Context, file: File): Uri? {
    return if (file.absolutePath.startsWith(publicDir().absolutePath)) scan(context, file)
    else copyToMediaStore(context, file)
  }

  private fun scan(context: Context, file: File): Uri? {
    val latch = CountDownLatch(1)
    var result: Uri? = null
    MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("video/mp4")) { _, uri ->
      result = uri
      latch.countDown()
    }
    latch.await(15, TimeUnit.SECONDS)
    return result
  }

  private fun copyToMediaStore(context: Context, file: File): Uri? {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
      put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
      put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
      put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$FOLDER")
      put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
      resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out, 1 shl 16) } }
      values.clear()
      values.put(MediaStore.Video.Media.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      file.delete()
      uri
    } catch (e: Exception) {
      Log.e(TAG, "Copy to gallery failed", e)
      resolver.delete(uri, null, null)
      null
    }
  }
}
