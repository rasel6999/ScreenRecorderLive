package com.macwap.screenrecorder.desktop

import com.macwap.screenrecorder.data.RecorderEngine
import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.LiveStatus
import com.macwap.screenrecorder.model.PlatformCapabilities
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.model.SessionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Desktop capture with the bundled ffmpeg program:
 * gdigrab on Windows, avfoundation on macOS, x11grab + PulseAudio on Linux.
 * Records to MP4, streams over RTMP/RTMPS, or both at once through the tee muxer.
 */
class DesktopRecorderEngine(
  private val bin: FfmpegBinaries,
  private val folder: File,
) : RecorderEngine {

  private val os = DesktopPaths.os
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val _state = MutableStateFlow(RecorderState())
  override val state: StateFlow<RecorderState> = _state.asStateFlow()

  override val capabilities = PlatformCapabilities(
    platformName = when (os) {
      DesktopOs.WINDOWS -> "Windows"
      DesktopOs.MAC -> "macOS"
      DesktopOs.LINUX -> "Linux"
    },
    audioModes = AudioMode.entries.toList(),
    supportsPause = false,
    supportsFacecam = false,
    supportsFloatingControls = false,
    supportsOrientation = false,
    supportsShowTouches = false,
    notes = when (os) {
      DesktopOs.WINDOWS -> "Computer sound needs \"Stereo Mix\" turned on in Sound settings, or a virtual cable such as VB-CABLE."
      DesktopOs.MAC -> "Allow Screen Recording and Microphone for this app in System Settings > Privacy & Security. Computer sound needs a virtual device such as BlackHole."
      DesktopOs.LINUX -> "Works on X11 sessions. On Wayland, log in with an X11 (Xorg) session to record."
    },
  )

  @Volatile private var process: Process? = null
  private var job: Job? = null
  @Volatile private var stopRequested = false
  private var startedAt = 0L

  override fun start(mode: SessionMode, settings: RecorderSettings) {
    if (_state.value.isActive) return
    if (mode != SessionMode.RECORD && settings.liveUrl() == null) {
      message("Add the server URL and stream key first")
      return
    }
    stopRequested = false
    _state.update {
      it.copy(
        status = SessionStatus.STARTING,
        mode = mode,
        isRecording = false,
        liveStatus = LiveStatus.OFF,
        livePlatform = if (mode == SessionMode.RECORD) null else settings.livePlatform,
        elapsedMs = 0,
        bitrateKbps = 0,
        countdown = 0,
      )
    }
    job = scope.launch { runSession(mode, settings) }
  }

  override fun pause() = message("Pause is not available on desktop yet")
  override fun resume() = Unit

  override fun stop() {
    stopRequested = true
    val p = process
    if (p == null) {
      job?.cancel()
      reset()
      return
    }
    _state.update { it.copy(status = SessionStatus.STOPPING) }
    scope.launch { quit(p) }
  }

  /** Called when the window closes so the MP4 is finished properly. */
  fun stopBlocking() {
    stopRequested = true
    process?.let { quit(it) }
  }

  override fun clearMessage() = _state.update { it.copy(message = null) }

  // region session

  private suspend fun runSession(mode: SessionMode, settings: RecorderSettings) {
    val ffmpeg = try {
      bin.ffmpeg
    } catch (e: Throwable) {
      fail("FFmpeg could not be loaded: ${e.message}")
      return
    }
    val audio = resolveAudio(ffmpeg, settings.audioMode)
    if (audio.warning != null) message(audio.warning)

    for (n in settings.countdownSec downTo 1) {
      if (stopRequested) return reset()
      _state.update { it.copy(status = SessionStatus.COUNTDOWN, countdown = n) }
      delay(1000)
    }
    if (stopRequested) return reset()

    val file = if (mode != SessionMode.LIVE) newFile() else null
    var attempts = 0
    while (true) {
      val result = runFfmpeg(ffmpeg, buildCommand(ffmpeg, mode, settings, audio, file))
      val wasLive = result.reachedLive
      if (stopRequested || mode != SessionMode.LIVE || !wasLive || attempts >= 3) {
        finish(file, result)
        return
      }
      // A live-only stream dropped: try to reconnect a few times.
      attempts++
      _state.update { it.copy(liveStatus = LiveStatus.RECONNECTING) }
      delay(3000)
      if (stopRequested) return finish(null, result)
    }
  }

  private class RunResult(val exitCode: Int, val lastError: String?, val reachedLive: Boolean)

  private fun runFfmpeg(ffmpeg: String, cmd: List<String>): RunResult {
    val p = try {
      ProcessBuilder(listOf(ffmpeg) + cmd).start()
    } catch (e: Exception) {
      return RunResult(-1, e.message, false)
    }
    process = p
    if (stopRequested) quit(p)
    var lastError: String? = null
    var started = false
    val mode = _state.value.mode
    p.inputStream.close()
    p.errorStream.bufferedReader().useLines { lines ->
      for (line in lines) {
        if (line.startsWith("frame=") || line.contains(" fps=")) {
          if (!started) {
            started = true
            if (startedAt == 0L) startedAt = System.currentTimeMillis()
            _state.update {
              it.copy(
                status = SessionStatus.RUNNING,
                isRecording = mode != SessionMode.LIVE,
                liveStatus = if (mode == SessionMode.RECORD) LiveStatus.OFF else if (it.liveStatus == LiveStatus.FAILED) LiveStatus.FAILED else LiveStatus.LIVE,
                countdown = 0,
              )
            }
          }
          val kbps = Regex("bitrate=\\s*([0-9.]+)kbits/s").find(line)?.groupValues?.get(1)?.toDoubleOrNull()
          _state.update {
            it.copy(
              elapsedMs = System.currentTimeMillis() - startedAt,
              bitrateKbps = kbps?.toLong() ?: it.bitrateKbps,
            )
          }
        } else if (line.contains("Slave muxer") && line.contains("failed")) {
          _state.update { it.copy(liveStatus = LiveStatus.FAILED) }
          message("The live stream failed. The recording goes on.")
        } else if (looksLikeError(line)) {
          lastError = line.substringAfter("] ").trim()
        }
      }
    }
    val code = runCatching { p.waitFor() }.getOrDefault(-1)
    process = null
    return RunResult(code, lastError, started && mode != SessionMode.RECORD)
  }

  private fun finish(file: File?, result: RunResult) {
    val saved = file != null && file.isFile && file.length() > 1024
    if (!saved) file?.delete()
    val msg = when {
      saved -> "Saved ${file!!.name}"
      !stopRequested && result.exitCode != 0 -> "Stopped: ${result.lastError ?: "FFmpeg exited with code ${result.exitCode}"}"
      else -> null
    }
    startedAt = 0
    _state.update {
      RecorderState(savedCount = it.savedCount + if (saved) 1 else 0, message = msg ?: it.message)
    }
  }

  private fun quit(p: Process) {
    runCatching {
      p.outputStream.write("q\n".toByteArray())
      p.outputStream.flush()
    }
    if (!p.waitFor(10, TimeUnit.SECONDS)) {
      p.destroy()
      if (!p.waitFor(3, TimeUnit.SECONDS)) p.destroyForcibly()
    }
  }

  private fun fail(text: String) {
    _state.update { RecorderState(savedCount = it.savedCount, message = text) }
  }

  private fun reset() {
    startedAt = 0
    _state.update { RecorderState(savedCount = it.savedCount, message = it.message) }
  }

  private fun message(text: String) = _state.update { it.copy(message = text) }

  private fun looksLikeError(line: String): Boolean {
    val l = line.lowercase()
    return l.contains("error") || l.contains("failed") || l.contains("refused") ||
      l.contains("permission denied") || l.contains("i/o error") || l.contains("cannot open")
  }

  private fun newFile(): File {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    folder.mkdirs()
    return File(folder, "Screen_$stamp.mp4")
  }

  // endregion

  // region command

  private class AudioPlan(val inputs: List<List<String>>, val warning: String?)

  private fun resolveAudio(ffmpeg: String, mode: AudioMode): AudioPlan {
    if (mode == AudioMode.NONE) return AudioPlan(emptyList(), null)
    return when (os) {
      DesktopOs.LINUX -> {
        val mic = listOf("-f", "pulse", "-i", "default")
        val sys = listOf("-f", "pulse", "-i", "@DEFAULT_MONITOR@")
        AudioPlan(
          when (mode) {
            AudioMode.MIC -> listOf(mic)
            AudioMode.INTERNAL -> listOf(sys)
            else -> listOf(sys, mic)
          },
          null,
        )
      }
      DesktopOs.WINDOWS -> {
        val devices = runCatching {
          val out = bin.run(listOf(ffmpeg, "-hide_banner", "-list_devices", "true", "-f", "dshow", "-i", "dummy"))
          Regex("\"([^\"]+)\"\\s*\\(audio\\)").findAll(out).map { it.groupValues[1] }.toList()
        }.getOrDefault(emptyList())
        pickDevices(mode, devices) { listOf("-f", "dshow", "-i", "audio=$it") }
      }
      DesktopOs.MAC -> {
        val devices = macDevices(ffmpeg).second
        val plan = pickDevices(mode, devices.map { it.second }) { name ->
          val index = devices.first { it.second == name }.first
          listOf("-f", "avfoundation", "-i", ":$index")
        }
        plan
      }
    }
  }

  private fun pickDevices(mode: AudioMode, devices: List<String>, input: (String) -> List<String>): AudioPlan {
    val loopbackWords = listOf("stereo mix", "what u hear", "cable output", "blackhole", "loopback", "soundflower", "monitor")
    val loopback = devices.firstOrNull { d -> loopbackWords.any { d.lowercase().contains(it) } }
    val mic = devices.firstOrNull { it != loopback }
    return when (mode) {
      AudioMode.MIC -> if (mic != null) AudioPlan(listOf(input(mic)), null)
      else AudioPlan(emptyList(), "No microphone found, so the video has no sound")
      AudioMode.INTERNAL -> if (loopback != null) AudioPlan(listOf(input(loopback)), null)
      else AudioPlan(mic?.let { listOf(input(it)) } ?: emptyList(), "No computer sound device found, so the microphone is used instead")
      else -> when {
        loopback != null && mic != null -> AudioPlan(listOf(input(loopback), input(mic)), null)
        mic != null -> AudioPlan(listOf(input(mic)), "No computer sound device found, so only the microphone is recorded")
        loopback != null -> AudioPlan(listOf(input(loopback)), null)
        else -> AudioPlan(emptyList(), "No audio device found, so the video has no sound")
      }
    }
  }

  /** avfoundation devices: video list and audio list as (index, name). */
  private fun macDevices(ffmpeg: String): Pair<List<Pair<Int, String>>, List<Pair<Int, String>>> {
    val out = runCatching {
      bin.run(listOf(ffmpeg, "-hide_banner", "-f", "avfoundation", "-list_devices", "true", "-i", ""))
    }.getOrDefault("")
    val video = mutableListOf<Pair<Int, String>>()
    val audio = mutableListOf<Pair<Int, String>>()
    var target = video
    val item = Regex("\\[(\\d+)] (.+)$")
    for (line in out.lines()) {
      when {
        line.contains("video devices") -> target = video
        line.contains("audio devices") -> target = audio
        else -> item.find(line)?.let { target += it.groupValues[1].toInt() to it.groupValues[2].trim() }
      }
    }
    return video to audio
  }

  private fun videoInput(ffmpeg: String, fps: Int): List<String> = when (os) {
    DesktopOs.WINDOWS -> listOf("-f", "gdigrab", "-framerate", "$fps", "-draw_mouse", "1", "-i", "desktop")
    DesktopOs.MAC -> {
      val screen = macDevices(ffmpeg).first.firstOrNull { it.second.startsWith("Capture screen") }?.first ?: 1
      listOf(
        "-f", "avfoundation", "-framerate", "$fps", "-capture_cursor", "1", "-capture_mouse_clicks", "1",
        "-pixel_format", "uyvy422", "-i", "$screen:none",
      )
    }
    DesktopOs.LINUX -> listOf(
      "-f", "x11grab", "-framerate", "$fps", "-draw_mouse", "1",
      "-i", System.getenv("DISPLAY")?.takeIf { it.isNotBlank() } ?: ":0.0",
    )
  }

  private fun buildCommand(
    ffmpeg: String,
    mode: SessionMode,
    s: RecorderSettings,
    audio: AudioPlan,
    file: File?,
  ): List<String> {
    val cmd = mutableListOf("-hide_banner", "-y", "-thread_queue_size", "1024")
    cmd += videoInput(ffmpeg, s.fps)
    var audioInputs = audio.inputs
    if (audioInputs.isEmpty() && mode != SessionMode.RECORD) {
      // YouTube and Facebook expect an audio track, so send silence.
      audioInputs = listOf(listOf("-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo"))
    }
    audioInputs.forEach { cmd += listOf("-thread_queue_size", "1024") + it }

    val res = s.resolution
    val filters = mutableListOf(
      "scale=trunc(oh*a/2)*2:trunc(min($res\\,ih)/2)*2:flags=bicubic",
      "format=yuv420p",
    )
    watermarkFilter(s.watermark)?.let { filters += it }
    var graph = "[0:v]${filters.joinToString(",")}[vout]"
    val audioMap = when (audioInputs.size) {
      0 -> null
      1 -> "1:a"
      else -> {
        graph += ";[1:a][2:a]amix=inputs=2:duration=longest:normalize=0[aout]"
        "[aout]"
      }
    }
    cmd += listOf("-filter_complex", graph, "-map", "[vout]")
    if (audioMap != null) cmd += listOf("-map", audioMap)

    val bitrate = s.videoBitrate()
    cmd += listOf(
      "-c:v", "libx264", "-preset", "veryfast", "-tune", "zerolatency",
      "-b:v", "$bitrate", "-maxrate", "$bitrate", "-bufsize", "${bitrate * 2}",
      "-g", "${s.fps * 2}", "-r", "${s.fps}",
    )
    if (audioMap != null) cmd += listOf("-c:a", "aac", "-b:a", "128k", "-ar", "44100", "-ac", "2")

    val url = s.liveUrl()
    when (mode) {
      SessionMode.RECORD -> cmd += listOf("-movflags", "+faststart", file!!.absolutePath)
      SessionMode.LIVE -> cmd += listOf("-f", "flv", url!!)
      SessionMode.LIVE_AND_RECORD -> {
        cmd += listOf("-flags:v", "+global_header")
        if (audioMap != null) cmd += listOf("-flags:a", "+global_header")
        val path = teeEscape(file!!.absolutePath.replace('\\', '/'))
        cmd += listOf("-f", "tee", "[f=mp4:movflags=+faststart]$path|[f=flv:onfail=ignore]${teeEscape(url!!)}")
      }
    }
    return cmd
  }

  private fun teeEscape(v: String) = v.replace("\\", "\\\\").replace("|", "\\|").replace("[", "\\[").replace("]", "\\]")

  /** drawtext needs option-level escaping, then quoting at the filter graph level. */
  private fun watermarkFilter(text: String): String? {
    val clean = text.trim().replace("'", "").replace("\n", " ")
    if (clean.isEmpty()) return null
    val font = DesktopPaths.watermarkFont() ?: return null
    fun opt(v: String) = "'" + v.replace("\\", "\\\\").replace(":", "\\:") + "'"
    val fontPath = font.absolutePath.replace('\\', '/')
    return "drawtext=fontfile=${opt(fontPath)}:text=${opt(clean)}:expansion=none" +
      ":fontcolor=white@0.9:fontsize=h/30:box=1:boxcolor=black@0.4:boxborderw=10" +
      ":x=w-tw-30:y=h-th-30"
  }

  // endregion

  init {
    // Keep the timer moving between ffmpeg progress lines.
    scope.launch {
      while (isActive) {
        delay(500)
        if (startedAt > 0 && _state.value.status == SessionStatus.RUNNING) {
          _state.update { it.copy(elapsedMs = System.currentTimeMillis() - startedAt) }
        }
      }
    }
  }
}
