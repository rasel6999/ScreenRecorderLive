package com.macwap.screenrecorder.platform

import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.macwap.screenrecorder.data.VideoLibrary
import com.macwap.screenrecorder.model.VideoItem
import com.macwap.screenrecorder.service.VideoSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/**
 * Lists the videos this app saved in Movies/ScreenRecorderLive through MediaStore.
 * [activityProvider] supplies the current activity for intents and delete confirmations.
 */
class AndroidVideoLibrary(
  context: Context,
  private val activityProvider: () -> Activity?,
) : VideoLibrary {
  private val appContext = context.applicationContext
  private val collection: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI

  override val folderDescription: String = "Movies/${VideoSaver.FOLDER}"

  override suspend fun list(): List<VideoItem> = withContext(Dispatchers.IO) {
    val items = mutableListOf<VideoItem>()
    val projection = arrayOf(
      MediaStore.Video.Media._ID,
      MediaStore.Video.Media.DISPLAY_NAME,
      MediaStore.Video.Media.DURATION,
      MediaStore.Video.Media.SIZE,
      MediaStore.Video.Media.DATE_ADDED,
    )
    val selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
    val args = arrayOf("${android.os.Environment.DIRECTORY_MOVIES}/${VideoSaver.FOLDER}%")
    val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    runCatching {
      appContext.contentResolver.query(
        collection, projection, selection, args, "${MediaStore.Video.Media.DATE_ADDED} DESC",
      )?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
        while (c.moveToNext()) {
          items += VideoItem(
            id = c.getLong(idCol).toString(),
            name = c.getString(nameCol) ?: "video.mp4",
            durationMs = c.getLong(durCol),
            sizeBytes = c.getLong(sizeCol),
            dateText = format.format(Date(c.getLong(dateCol) * 1000)),
          )
        }
      }
    }.onFailure { Log.w(TAG, "query failed", it) }
    items
  }

  override suspend fun thumbnail(item: VideoItem): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
      appContext.contentResolver.loadThumbnail(uriOf(item), Size(320, 180), null).asImageBitmap()
    }.getOrNull()
  }

  override fun open(item: VideoItem) {
    launch(
      Intent(Intent.ACTION_VIEW).setDataAndType(uriOf(item), "video/mp4")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )
  }

  override fun share(item: VideoItem) {
    val send = Intent(Intent.ACTION_SEND).setType("video/mp4")
      .putExtra(Intent.EXTRA_STREAM, uriOf(item))
      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    launch(Intent.createChooser(send, "Share video"))
  }

  override suspend fun delete(item: VideoItem): Boolean = withContext(Dispatchers.IO) {
    val uri = uriOf(item)
    try {
      appContext.contentResolver.delete(uri, null, null) > 0
    } catch (e: SecurityException) {
      // Files from an earlier install belong to another app id; ask the user to confirm.
      val activity = activityProvider() ?: return@withContext false
      val sender = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
          MediaStore.createDeleteRequest(appContext.contentResolver, listOf(uri)).intentSender
        e is RecoverableSecurityException -> e.userAction.actionIntent.intentSender
        else -> null
      } ?: return@withContext false
      withContext(Dispatchers.Main) {
        runCatching { activity.startIntentSenderForResult(sender, 4242, null, 0, 0, 0) }
      }
      false
    }
  }

  override val canEdit: Boolean = true

  override fun edit(item: VideoItem) {
    val ctx = activityProvider() ?: appContext
    runCatching { com.macwap.screenrecorder.editor.EditorActivity.start(ctx, uriOf(item)) }
      .onFailure { Log.w(TAG, "Editor failed", it) }
  }

  override fun openFolder() {
    launch(Intent(Intent.ACTION_VIEW).setDataAndType(collection, "video/*"))
  }

  private fun uriOf(item: VideoItem): Uri = ContentUris.withAppendedId(collection, item.id.toLong())

  private fun launch(intent: Intent) {
    val activity = activityProvider()
    try {
      if (activity != null) {
        activity.startActivity(intent)
      } else {
        appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      }
    } catch (e: Exception) {
      Log.w(TAG, "No app to handle $intent", e)
    }
  }

  private companion object {
    const val TAG = "VideoLibrary"
  }
}
