package com.macwap.screenrecorder.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.macwap.screenrecorder.data.VideoLibrary
import com.macwap.screenrecorder.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.awt.Desktop
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

/** Lists the MP4 files in the app's video folder. Thumbnails and durations come from ffmpeg/ffprobe. */
class DesktopVideoLibrary(
  private val bin: FfmpegBinaries,
  private val folder: File,
) : VideoLibrary {

  private val durations = ConcurrentHashMap<String, Long>()

  override val folderDescription: String = folder.absolutePath

  override suspend fun list(): List<VideoItem> = withContext(Dispatchers.IO) {
    val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    (folder.listFiles { f -> f.isFile && !f.name.startsWith(".") && f.extension.equals("mp4", ignoreCase = true) } ?: emptyArray())
      .sortedByDescending { it.lastModified() }
      .map { f ->
        VideoItem(
          id = f.absolutePath,
          name = f.name,
          durationMs = duration(f),
          sizeBytes = f.length(),
          dateText = format.format(Date(f.lastModified())),
        )
      }
  }

  private fun duration(f: File): Long {
    val key = "${f.absolutePath}:${f.lastModified()}:${f.length()}"
    durations[key]?.let { return it }
    val ms = runCatching {
      bin.run(
        listOf(bin.ffprobe, "-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", f.absolutePath),
        timeoutSec = 10,
      ).trim().lines().first().toDouble().times(1000).toLong()
    }.getOrDefault(0L)
    durations[key] = ms
    return ms
  }

  override suspend fun thumbnail(item: VideoItem): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
      val src = File(item.id)
      val thumb = File(DesktopPaths.cacheFolder(), "${src.nameWithoutExtension}_${src.lastModified()}.png")
      for (at in listOf("1", "0")) {
        if (thumb.isFile) break
        bin.run(
          listOf(bin.ffmpeg, "-hide_banner", "-y", "-ss", at, "-i", src.absolutePath, "-frames:v", "1", "-vf", "scale=320:-2", thumb.absolutePath),
          timeoutSec = 15,
        )
      }
      if (thumb.isFile) Image.makeFromEncoded(thumb.readBytes()).toComposeImageBitmap() else null
    }.getOrNull()
  }

  override fun open(item: VideoItem) {
    runCatching { Desktop.getDesktop().open(File(item.id)) }
  }

  /** Desktop has no share sheet, so this shows the file in its folder. */
  override fun share(item: VideoItem) {
    val file = File(item.id)
    val shown = runCatching {
      val desktop = Desktop.getDesktop()
      if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
        desktop.browseFileDirectory(file)
        true
      } else {
        false
      }
    }.getOrDefault(false)
    if (!shown) {
      when (DesktopPaths.os) {
        DesktopOs.WINDOWS -> runCatching { ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start() }
        else -> openFolder()
      }
    }
  }

  override suspend fun delete(item: VideoItem): Boolean = withContext(Dispatchers.IO) {
    val file = File(item.id)
    // Prefer the Recycle Bin / Trash so a delete can be undone. Some Linux desktops have no Desktop API at all.
    val trashed = runCatching {
      val desktop = Desktop.getDesktop()
      desktop.isSupported(Desktop.Action.MOVE_TO_TRASH) && desktop.moveToTrash(file)
    }.getOrDefault(false)
    trashed || file.delete()
  }

  override fun openFolder() {
    runCatching { Desktop.getDesktop().open(folder) }
  }
}
