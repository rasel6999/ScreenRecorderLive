package com.macwap.screenrecorder.desktop

import org.bytedeco.javacpp.Loader
import java.util.concurrent.TimeUnit

/** Finds the ffmpeg and ffprobe programs bundled by the JavaCV FFmpeg presets. */
class FfmpegBinaries {
  val ffmpeg: String by lazy { Loader.load(org.bytedeco.ffmpeg.ffmpeg::class.java) }
  val ffprobe: String by lazy { Loader.load(org.bytedeco.ffmpeg.ffprobe::class.java) }

  /** Runs a short command and returns its combined output. */
  fun run(args: List<String>, timeoutSec: Long = 15): String {
    val process = ProcessBuilder(args).redirectErrorStream(true).start()
    val out = StringBuilder()
    val reader = Thread {
      runCatching { process.inputStream.bufferedReader().forEachLine { out.appendLine(it) } }
    }.apply { isDaemon = true; start() }
    if (!process.waitFor(timeoutSec, TimeUnit.SECONDS)) process.destroyForcibly()
    reader.join(1000)
    return out.toString()
  }
}
