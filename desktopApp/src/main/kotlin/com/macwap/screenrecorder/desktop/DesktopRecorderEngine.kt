package com.macwap.screenrecorder.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.macwap.screenrecorder.data.RecorderEngine
import com.macwap.screenrecorder.data.SettingsRepository
import com.macwap.screenrecorder.model.FacecamBackground
import com.macwap.screenrecorder.model.FacecamShape
import com.macwap.screenrecorder.model.FacecamSize
import com.macwap.screenrecorder.model.ImageTarget
import com.macwap.screenrecorder.model.WatermarkPosition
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
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
  private val settingsRepo: SettingsRepository,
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
    supportsPause = true,
    supportsFacecam = true,
    supportsFloatingControls = true,
    supportsOrientation = false,
    supportsShowTouches = false,
    supportsImagePick = true,
    supportsFacecamEffects = false,
    supportsMultiStream = true,
    supportsScreenshot = true,
    appVersion = System.getProperty("jpackage.app-version") ?: "dev",
    notes = when (os) {
      DesktopOs.WINDOWS -> "Computer sound needs \"Stereo Mix\" turned on in Sound settings, or a virtual cable such as VB-CABLE."
      DesktopOs.MAC -> "Allow Screen Recording and Microphone for this app in System Settings > Privacy & Security. Computer sound needs a virtual device such as BlackHole."
      DesktopOs.LINUX -> "Works on X11 sessions. On Wayland, log in with an X11 (Xorg) session to record."
    },
  )

  /** Set by main: opens the screenshot area picker. */
  var onScreenshot: () -> Unit = {}
  var hotkeyHints: List<Pair<String, String>> = emptyList()
  override fun takeScreenshot() = onScreenshot()
  override val shortcutHints: List<Pair<String, String>> get() = hotkeyHints

  @Volatile private var process: Process? = null

  private var job: Job? = null
  @Volatile private var stopRequested = false
  /** Set by pause or the camera button: end this part and start the next one. */
  @Volatile private var restartRequested = false
  @Volatile private var paused = false
  @Volatile private var camOn = false
  /** Time recorded in finished parts, and when the running part started. */
  @Volatile private var doneMs = 0L
  @Volatile private var partStartedAt = 0L

  override fun start(mode: SessionMode, settings: RecorderSettings) {
    if (_state.value.isActive) return
    if (mode != SessionMode.RECORD && settings.liveUrl() == null) {
      message("Add the server URL and stream key first")
      return
    }
    stopRequested = false
    restartRequested = false
    paused = false
    camOn = settings.facecam
    doneMs = 0
    partStartedAt = 0
    _state.update {
      it.copy(
        // The countdown shows at once; FFmpeg and the devices get ready while it runs.
        status = if (settings.countdownSec > 0) SessionStatus.COUNTDOWN else SessionStatus.STARTING,
        mode = mode,
        isRecording = false,
        liveStatus = LiveStatus.OFF,
        livePlatform = if (mode == SessionMode.RECORD) null else settings.livePlatform,
        elapsedMs = 0,
        bitrateKbps = 0,
        countdown = settings.countdownSec,
        facecamOn = camOn,
        audioMode = settings.audioMode,
      )
    }
    job = scope.launch(Dispatchers.IO) { runSession(mode, settings) }
  }

  override fun pause() {
    val st = _state.value
    if (st.status != SessionStatus.RUNNING) return
    if (st.mode != SessionMode.RECORD) {
      message("Pause works for recordings. A live stream keeps going.")
      return
    }
    paused = true
    restartRequested = true
    _state.update { it.copy(status = SessionStatus.PAUSED) }
    process?.let { p -> scope.launch { quit(p) } }
  }

  override fun resume() {
    if (!paused) return
    paused = false
    _state.update { it.copy(status = SessionStatus.STARTING) }
  }

  override fun toggleFacecam() {
    val st = _state.value
    if (!st.isActive || st.status == SessionStatus.STOPPING || st.status == SessionStatus.SAVING) return
    camOn = !camOn
    _state.update { it.copy(facecamOn = camOn) }
    // The camera is part of the FFmpeg command, so start a new part with or without it.
    if (st.status == SessionStatus.RUNNING) {
      restartRequested = true
      process?.let { p -> scope.launch { quit(p) } }
    }
  }

  override fun stop() {
    stopRequested = true
    val p = process
    _state.update { it.copy(status = if (it.status == SessionStatus.COUNTDOWN) it.status else SessionStatus.STOPPING) }
    if (p != null) scope.launch { quit(p) }
    else if (job?.isActive != true) reset()
  }

  /** Called when the window closes so the MP4 is finished properly. */
  fun stopBlocking() {
    stopRequested = true
    process?.let { quit(it) }
    runCatching { kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeoutOrNull(20_000) { job?.join() } } }
  }

  override fun clearMessage() = _state.update { it.copy(message = null) }

  override fun pickImage(target: ImageTarget) {
    java.awt.EventQueue.invokeLater {
      val dialog = java.awt.FileDialog(null as java.awt.Frame?, "Choose a picture", java.awt.FileDialog.LOAD)
      dialog.setFilenameFilter { _, name -> name.lowercase().let { n -> listOf(".png", ".jpg", ".jpeg", ".webp", ".bmp").any(n::endsWith) } }
      dialog.isVisible = true
      val name = dialog.file ?: return@invokeLater
      val path = File(dialog.directory, name).absolutePath
      when (target) {
        ImageTarget.WATERMARK -> settingsRepo.update { it.copy(watermarkImage = path) }
        ImageTarget.FACECAM -> settingsRepo.update { it.copy(facecamImage = path, facecamBackground = FacecamBackground.IMAGE) }
      }
    }
  }

  override suspend fun loadImage(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
      val img = javax.imageio.ImageIO.read(File(path)) ?: return@runCatching null
      img.toComposeImageBitmap()
    }.getOrNull()
  }

  // region session

  private suspend fun runSession(mode: SessionMode, settings: RecorderSettings) {
    // Getting FFmpeg, the sound devices and the camera ready takes a second or two, mostly on
    // Windows. It runs alongside the countdown, so recording starts right when the count ends.
    val prep = scope.async(Dispatchers.IO) {
      val ff = bin.ffmpeg
      val audio = resolveAudio(ff, settings.audioMode)
      val cam = if (camOn) findCamera(ff) else null
      if (os == DesktopOs.WINDOWS) useDdagrab
      Triple(ff, audio, cam)
    }

    for (n in settings.countdownSec downTo 1) {
      if (stopRequested) { prep.cancel(); return reset() }
      _state.update { it.copy(status = SessionStatus.COUNTDOWN, countdown = n) }
      delay(1000)
    }
    if (stopRequested) { prep.cancel(); return reset() }
    _state.update { it.copy(status = SessionStatus.STARTING, countdown = 0) }

    val (ffmpeg, audio, firstCamera) = try {
      prep.await()
    } catch (e: Throwable) {
      fail("FFmpeg could not be loaded: ${e.message}")
      return
    }
    if (stopRequested) return reset()
    if (audio.warning != null) message(audio.warning)
    var camera = firstCamera
    if (camOn && camera == null) noCamera()

    val records = mode != SessionMode.LIVE
    val file = if (records) newFile() else null
    val parts = mutableListOf<File>()
    var attempts = 0
    var last = RunResult(0, null, false)
    while (!stopRequested) {
      if (paused) {
        delay(120)
        continue
      }
      if (camOn && camera == null) {
        camera = findCamera(ffmpeg)
        if (camera == null) noCamera()
      }
      val part = if (records) File(folder, ".${file!!.nameWithoutExtension}.part${parts.size + 1}.mp4") else null
      restartRequested = false
      last = runFfmpeg(ffmpeg, buildCommand(ffmpeg, mode, settings, audio, part, if (camOn) camera else null))
      if (partStartedAt > 0) {
        doneMs += System.currentTimeMillis() - partStartedAt
        partStartedAt = 0
      }
      if (part != null) {
        if (part.isFile && part.length() > 1024) parts += part else part.delete()
      }
      if (stopRequested || restartRequested || paused) continue
      // FFmpeg ended by itself. If it never got going with the camera, the camera is the likely
      // cause (busy in another app, or a size it does not offer): go on without it.
      if (!last.started && camOn && camera != null) {
        camOn = false
        camera = null
        _state.update { it.copy(facecamOn = false) }
        message("The camera could not open, so recording goes on without the facecam")
        continue
      }
      if (mode == SessionMode.LIVE && last.reachedLive && attempts < 3) {
        attempts++
        _state.update { it.copy(liveStatus = LiveStatus.RECONNECTING) }
        delay(3000)
        continue
      }
      break
    }
    finish(file, parts, last, ffmpeg)
  }

  private fun noCamera() {
    camOn = false
    _state.update { it.copy(facecamOn = false) }
    message("No camera found, so the facecam is off")
  }

  private class RunResult(val exitCode: Int, val lastError: String?, val reachedLive: Boolean, val started: Boolean = false)

  private fun runFfmpeg(ffmpeg: String, cmd: List<String>): RunResult {
    val p = try {
      ProcessBuilder(listOf(ffmpeg) + cmd).start()
    } catch (e: Exception) {
      return RunResult(-1, e.message, false)
    }
    process = p
    if (stopRequested || restartRequested) quit(p)
    var lastError: String? = null
    var started = false
    val mode = _state.value.mode
    p.inputStream.close()
    p.errorStream.bufferedReader().useLines { lines ->
      for (line in lines) {
        if (line.startsWith("frame=") || line.contains(" fps=")) {
          if (!started) {
            started = true
            partStartedAt = System.currentTimeMillis()
            _state.update {
              it.copy(
                status = if (it.status == SessionStatus.STOPPING || paused) it.status else SessionStatus.RUNNING,
                isRecording = mode != SessionMode.LIVE,
                liveStatus = if (mode == SessionMode.RECORD) LiveStatus.OFF else if (it.liveStatus == LiveStatus.FAILED) LiveStatus.FAILED else LiveStatus.LIVE,
                countdown = 0,
              )
            }
          }
          val kbps = Regex("bitrate=\\s*([0-9.]+)kbits/s").find(line)?.groupValues?.get(1)?.toDoubleOrNull()
          _state.update { it.copy(elapsedMs = elapsedNow(), bitrateKbps = kbps?.toLong() ?: it.bitrateKbps) }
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
    return RunResult(code, lastError, started && mode != SessionMode.RECORD, started)
  }

  private fun elapsedNow(): Long = doneMs + if (partStartedAt > 0) System.currentTimeMillis() - partStartedAt else 0

  private fun finish(file: File?, parts: List<File>, result: RunResult, ffmpeg: String) {
    var saved = false
    if (file != null && parts.isNotEmpty()) {
      _state.update { it.copy(status = SessionStatus.SAVING) }
      saved = if (parts.size == 1) {
        parts[0].renameTo(file)
      } else {
        val list = File(folder, ".${file.nameWithoutExtension}.parts.txt")
        list.writeText(parts.joinToString("\n") { "file '" + it.absolutePath.replace('\\', '/').replace("'", "'\\''") + "'" })
        val out = runCatching {
          bin.run(listOf(ffmpeg, "-hide_banner", "-y", "-f", "concat", "-safe", "0", "-i", list.absolutePath, "-c", "copy", "-movflags", "+faststart", file.absolutePath), 600)
        }
        list.delete()
        val ok = out.isSuccess && file.isFile && file.length() > 1024
        if (ok) parts.forEach { it.delete() }
        else {
          // Keep the parts as separate videos rather than lose them.
          parts.forEachIndexed { i, f -> f.renameTo(File(folder, "${file.nameWithoutExtension}_${i + 1}.mp4")) }
        }
        ok
      }
    }
    val msg = when {
      saved -> "Saved ${file!!.name}"
      !stopRequested && result.exitCode != 0 -> "Stopped: ${result.lastError ?: "FFmpeg exited with code ${result.exitCode}"}"
      else -> null
    }
    partStartedAt = 0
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
    partStartedAt = 0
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

  /**
   * Windows: Desktop Duplication (ddagrab) copies the screen on the GPU. gdigrab uses BitBlt with
   * CAPTUREBLT, which makes the cursor and see-through windows blink on every frame, so it is only
   * the fallback for computers where ddagrab does not start (old drivers, remote desktop).
   */
  private val useDdagrab: Boolean by lazy {
    os == DesktopOs.WINDOWS && runCatching {
      val out = bin.run(
        listOf(bin.ffmpeg, "-hide_banner", "-f", "lavfi", "-i", "ddagrab=framerate=5", "-vf", "hwdownload,format=bgra", "-frames:v", "1", "-f", "null", "-"),
        timeoutSec = 10,
      )
      !out.contains("Error", ignoreCase = true) && !out.contains("No such filter") && out.contains("frame=")
    }.getOrDefault(false)
  }

  private fun videoInput(ffmpeg: String, fps: Int): List<String> = when (os) {
    DesktopOs.WINDOWS -> if (useDdagrab) {
      listOf("-f", "lavfi", "-i", "ddagrab=output_idx=0:framerate=$fps:draw_mouse=1")
    } else {
      listOf("-f", "gdigrab", "-framerate", "$fps", "-draw_mouse", "1", "-i", "desktop")
    }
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

  /** A webcam as FFmpeg input arguments, or null when none is found. */
  private fun findCamera(ffmpeg: String): List<String>? = when (os) {
    DesktopOs.WINDOWS -> {
      val out = runCatching {
        bin.run(listOf(ffmpeg, "-hide_banner", "-list_devices", "true", "-f", "dshow", "-i", "dummy"))
      }.getOrDefault("")
      Regex("\"([^\"]+)\"\\s*\\(video\\)").find(out)?.groupValues?.get(1)?.let {
        listOf("-f", "dshow", "-rtbufsize", "64M", "-i", "video=$it")
      }
    }
    DesktopOs.MAC -> macDevices(ffmpeg).first.firstOrNull { !it.second.startsWith("Capture screen") }?.let {
      listOf("-f", "avfoundation", "-framerate", "30", "-video_size", "1280x720", "-i", "${it.first}:none")
    }
    DesktopOs.LINUX -> (0..3).map { File("/dev/video$it") }.firstOrNull { it.exists() }?.let {
      listOf("-f", "v4l2", "-i", it.absolutePath)
    }
  }

  /** Pictures that shape the facecam: where it shows (white) and its border ring. */
  private fun camMasks(shape: FacecamShape, size: Int, border: Boolean): Pair<File, File?> {
    val dir = DesktopPaths.cacheFolder()
    fun draw(name: String, paint: (java.awt.Graphics2D) -> Unit): File {
      val img = java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB)
      val g = img.createGraphics()
      g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
      paint(g)
      g.dispose()
      return File(dir, name).also { javax.imageio.ImageIO.write(img, "png", it) }
    }
    val ring = if (border) (size / 34).coerceAtLeast(3) else 0
    fun shapeOf(inset: Float): java.awt.Shape {
      val w = size - 2 * inset
      return when (shape) {
        FacecamShape.CIRCLE -> java.awt.geom.Ellipse2D.Float(inset, inset, w, w)
        FacecamShape.ROUNDED -> java.awt.geom.RoundRectangle2D.Float(inset, inset, w, w, w * .36f, w * .36f)
        FacecamShape.SQUARE -> java.awt.geom.Rectangle2D.Float(inset, inset, w, w)
      }
    }
    val mask = draw("cam-alpha-${shape.name}-$size-$ring.png") { g ->
      // Opaque inside the shape, see-through outside: FFmpeg reads it with alphaextract.
      g.color = java.awt.Color.WHITE
      g.fill(shapeOf(ring.toFloat()))
    }
    val frame = if (ring == 0) null else draw("cam-ring-${shape.name}-$size-$ring.png") { g ->
      val area = java.awt.geom.Area(shapeOf(0f))
      area.subtract(java.awt.geom.Area(shapeOf(ring.toFloat())))
      g.color = java.awt.Color(255, 255, 255, 235)
      g.fill(area)
    }
    return mask to frame
  }

  private fun buildCommand(
    ffmpeg: String,
    mode: SessionMode,
    s: RecorderSettings,
    audio: AudioPlan,
    file: File?,
    camera: List<String>?,
  ): List<String> {
    val cmd = mutableListOf("-hide_banner", "-y", "-thread_queue_size", "1024")
    cmd += videoInput(ffmpeg, s.fps)
    var next = 1
    var audioInputs = audio.inputs
    if (audioInputs.isEmpty() && mode != SessionMode.RECORD) {
      // YouTube and Facebook expect an audio track, so send silence.
      audioInputs = listOf(listOf("-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo"))
    }
    val audioIdx = audioInputs.map { cmd += listOf("-thread_queue_size", "1024") + it; next++ }

    val res = s.resolution
    val base = mutableListOf(
      "scale=trunc(oh*a/2)*2:trunc(min($res\\,ih)/2)*2:flags=bicubic",
      "format=yuv420p",
    )
    watermarkFilter(s)?.let { base += it }
    // ddagrab frames live on the GPU; bring them to memory before scaling.
    if (os == DesktopOs.WINDOWS && useDdagrab) base.add(0, "hwdownload,format=bgra")
    val graph = mutableListOf("[0:v]${base.joinToString(",")}[v0]")
    var last = "[v0]"
    val margin = 28
    val wmCorner = s.watermarkPosition

    // Logo picture, scaled to a share of the video width.
    val logo = s.watermarkImage.takeIf { it.isNotBlank() && File(it).isFile }
    if (logo != null) {
      cmd += listOf("-loop", "1", "-framerate", "${s.fps}", "-i", logo)
      val idx = next++
      val alpha = s.watermarkOpacity.coerceIn(10, 100) / 100.0
      val w = "trunc(main_w*${s.watermarkSize.percent}/200)*2"
      graph += "[$idx:v]format=rgba,colorchannelmixer=aa=$alpha[logo_raw]"
      // scale2ref sizes the logo from the video and passes the video through.
      graph += "[logo_raw]${last}scale2ref=w='$w':h='trunc(ow/a/2)*2'[logo][vlogo]"
      val (x, y) = corner(wmCorner, margin, textBelow = s.watermark.isNotBlank())
      graph += "[vlogo][logo]overlay=$x:$y:shortest=1:format=auto[v1]"
      last = "[v1]"
    }

    if (camera != null) {
      val sizePx = (res * when (s.facecamSize) {
        FacecamSize.SMALL -> 0.20
        FacecamSize.MEDIUM -> 0.27
        FacecamSize.LARGE -> 0.36
      }).toInt() / 2 * 2
      val (maskFile, ringFile) = camMasks(s.facecamShape, sizePx, s.facecamBorder)
      cmd += listOf("-thread_queue_size", "512") + camera
      val camIdx = next++
      cmd += listOf("-loop", "1", "-framerate", "${s.fps}", "-i", maskFile.absolutePath)
      val maskIdx = next++
      val ringIdx = ringFile?.let { cmd += listOf("-loop", "1", "-framerate", "${s.fps}", "-i", it.absolutePath); next++ }
      val flip = if (s.facecamMirror) ",hflip" else ""
      graph += "[$camIdx:v]crop='min(iw,ih)':'min(iw,ih)',scale=$sizePx:$sizePx$flip,fps=${s.fps},format=yuva420p[cam]"
      graph += "[$maskIdx:v]format=rgba,alphaextract[cmask]"
      graph += "[cam][cmask]alphamerge[camm]"
      // The camera goes in the bottom corner across from the watermark.
      val camCorner = when (wmCorner) {
        WatermarkPosition.BOTTOM_LEFT -> WatermarkPosition.BOTTOM_RIGHT
        else -> WatermarkPosition.BOTTOM_LEFT
      }
      val (x, y) = corner(camCorner, margin)
      graph += "${last}[camm]overlay=$x:$y:shortest=1:format=auto[v2]"
      last = "[v2]"
      if (ringIdx != null) {
        graph += "${last}[$ringIdx:v]overlay=$x:$y:shortest=1:format=auto[v3]"
        last = "[v3]"
      }
    }
    graph += "${last}format=yuv420p[vout]"

    val audioMap = when (audioIdx.size) {
      0 -> null
      1 -> "${audioIdx[0]}:a"
      else -> {
        graph += "[${audioIdx[0]}:a][${audioIdx[1]}:a]amix=inputs=2:duration=longest:normalize=0[aout]"
        "[aout]"
      }
    }
    cmd += listOf("-filter_complex", graph.joinToString(";"), "-map", "[vout]")
    if (audioMap != null) cmd += listOf("-map", audioMap)

    val bitrate = s.videoBitrate()
    cmd += listOf(
      "-c:v", "libx264", "-preset", "veryfast", "-tune", "zerolatency",
      "-b:v", "$bitrate", "-maxrate", "$bitrate", "-bufsize", "${bitrate * 2}",
      "-g", "${s.fps * 2}", "-r", "${s.fps}",
    )
    if (audioMap != null) cmd += listOf("-c:a", "aac", "-b:a", "128k", "-ar", "44100", "-ac", "2")

    // The main platform first, then any extra ones that have a stream key.
    val urls = if (mode == SessionMode.RECORD) emptyList() else
      listOfNotNull(s.liveUrl()) + s.readyExtraPlatforms().mapNotNull { s.liveUrl(it) }
    val outs = mutableListOf<String>()
    if (file != null) outs += "[f=mp4:movflags=+faststart]${teeEscape(file.absolutePath.replace('\\', '/'))}"
    urls.forEachIndexed { i, u -> outs += "[f=flv:onfail=${if (i == 0 && file == null) "abort" else "ignore"}]${teeEscape(u)}" }
    when {
      mode == SessionMode.RECORD -> cmd += listOf("-movflags", "+faststart", file!!.absolutePath)
      outs.size == 1 -> cmd += listOf("-f", "flv", urls.first())
      else -> {
        cmd += listOf("-flags:v", "+global_header")
        if (audioMap != null) cmd += listOf("-flags:a", "+global_header")
        cmd += listOf("-f", "tee", outs.joinToString("|"))
      }
    }
    return cmd
  }

  /** Overlay position for a picture in a corner of the video. */
  private fun corner(c: WatermarkPosition, m: Int, textBelow: Boolean = false): Pair<String, String> {
    val lift = if (textBelow) "-main_h/18" else ""
    return when (c) {
      WatermarkPosition.TOP_LEFT -> "$m" to "$m"
      WatermarkPosition.TOP_RIGHT -> "main_w-overlay_w-$m" to "$m"
      WatermarkPosition.BOTTOM_LEFT -> "$m" to "main_h-overlay_h-$m$lift"
      WatermarkPosition.BOTTOM_RIGHT -> "main_w-overlay_w-$m" to "main_h-overlay_h-$m$lift"
    }
  }

  private fun teeEscape(v: String) = v.replace("\\", "\\\\").replace("|", "\\|").replace("[", "\\[").replace("]", "\\]")

  /** drawtext needs option-level escaping, then quoting at the filter graph level. */
  private fun watermarkFilter(s: RecorderSettings): String? {
    val clean = s.watermark.trim().replace("'", "").replace("\n", " ")
    if (clean.isEmpty()) return null
    val font = DesktopPaths.watermarkFont() ?: return null
    fun opt(v: String) = "'" + v.replace("\\", "\\\\").replace(":", "\\:") + "'"
    val fontPath = font.absolutePath.replace('\\', '/')
    val alpha = s.watermarkOpacity.coerceIn(10, 100) / 100.0
    val size = when (s.watermarkSize.name) { "SMALL" -> "h/42"; "LARGE" -> "h/22"; else -> "h/30" }
    val (x, y) = when (s.watermarkPosition) {
      WatermarkPosition.TOP_LEFT -> "30" to "30"
      WatermarkPosition.TOP_RIGHT -> "w-tw-30" to "30"
      WatermarkPosition.BOTTOM_LEFT -> "30" to "h-th-30"
      WatermarkPosition.BOTTOM_RIGHT -> "w-tw-30" to "h-th-30"
    }
    return "drawtext=fontfile=${opt(fontPath)}:text=${opt(clean)}:expansion=none" +
      ":fontcolor=white@$alpha:fontsize=$size:box=1:boxcolor=black@${alpha * 0.45}:boxborderw=10" +
      ":x=$x:y=$y"
  }

  // endregion

  init {
    // If the app is closed hard (logout, kill), still stop FFmpeg so it does not keep recording on its own.
    Runtime.getRuntime().addShutdownHook(Thread {
      process?.let { p ->
        runCatching {
          p.outputStream.write("q\n".toByteArray())
          p.outputStream.flush()
          if (!p.waitFor(5, TimeUnit.SECONDS)) p.destroyForcibly()
        }
      }
    })
    recoverParts()
  }

  /** Parts left behind by a crash become normal videos instead of hidden files. */
  private fun recoverParts() {
    runCatching {
      folder.listFiles { f -> f.isFile && f.name.startsWith(".Screen_") && f.name.contains(".part") && f.name.endsWith(".mp4") }
        ?.forEach { f ->
          if (f.length() > 1024) f.renameTo(File(folder, "Recovered_" + f.name.removePrefix(".").replace(".part", "_part"))) else f.delete()
        }
      folder.listFiles { f -> f.name.startsWith(".Screen_") && f.name.endsWith(".parts.txt") }?.forEach { it.delete() }
    }
  }

  init {
    // Keep the timer moving between ffmpeg progress lines.
    scope.launch {
      while (isActive) {
        delay(500)
        if (partStartedAt > 0 && _state.value.status == SessionStatus.RUNNING) {
          _state.update { it.copy(elapsedMs = elapsedNow()) }
        }
      }
    }
  }

  init {
    // Unpack FFmpeg and test the Windows capture once at launch, so the first recording starts fast.
    scope.launch(Dispatchers.IO) {
      runCatching {
        bin.ffmpeg
        if (os == DesktopOs.WINDOWS) useDdagrab
      }
    }
  }
}
