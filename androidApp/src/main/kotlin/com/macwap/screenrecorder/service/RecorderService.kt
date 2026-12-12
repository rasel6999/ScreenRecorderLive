package com.macwap.screenrecorder.service

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.media.ImageReader
import android.os.HandlerThread
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.LifecycleService
import com.macwap.screenrecorder.MainActivity
import com.macwap.screenrecorder.R
import com.macwap.screenrecorder.data.SettingsRepository
import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.LiveStatus
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.model.SessionStatus
import com.macwap.screenrecorder.model.VideoOrientation
import com.macwap.screenrecorder.model.WatermarkPosition
import com.macwap.screenrecorder.overlay.ChatOverlay
import com.macwap.screenrecorder.overlay.CountdownOverlay
import com.macwap.screenrecorder.overlay.DrawOverlay
import com.macwap.screenrecorder.stream.MultiStream
import com.macwap.screenrecorder.overlay.FacecamWindow
import com.macwap.screenrecorder.overlay.FloatingControls
import com.macwap.screenrecorder.platform.AndroidKeyValueStore
import com.macwap.screenrecorder.ui.formatElapsed
import com.pedro.common.ConnectChecker
import com.pedro.common.VideoCodec
import com.pedro.encoder.input.gl.render.filters.`object`.ImageObjectFilterRender
import com.pedro.encoder.input.sources.audio.AudioSource
import com.pedro.encoder.input.sources.audio.InternalAudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.audio.SilenceAudioSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.encoder.utils.gl.TranslateTo
import com.pedro.library.base.recording.RecordController
import com.pedro.library.base.StreamBase
import com.pedro.library.generic.GenericStream
import com.pedro.rtmp.rtmp.RtmpClient
import com.pedro.library.util.BitrateAdapter
import java.io.File

/**
 * Foreground service that owns the MediaProjection and the RootEncoder [GenericStream].
 * It records to MP4, streams over RTMP/RTMPS/SRT, or does both at once.
 */
class RecorderService : LifecycleService(), ConnectChecker {

  companion object {
    private const val TAG = "RecorderService"
    const val ACTION_START = "com.macwap.screenrecorder.action.START"
    const val ACTION_STOP = "com.macwap.screenrecorder.action.STOP"
    const val ACTION_PAUSE = "com.macwap.screenrecorder.action.PAUSE"
    const val ACTION_RESUME = "com.macwap.screenrecorder.action.RESUME"
    const val ACTION_TOGGLE_FACECAM = "com.macwap.screenrecorder.action.TOGGLE_FACECAM"
    const val ACTION_TOGGLE_MIC = "com.macwap.screenrecorder.action.TOGGLE_MIC"
    const val ACTION_SET_AUDIO = "com.macwap.screenrecorder.action.SET_AUDIO"
    const val ACTION_START_READY = "com.macwap.screenrecorder.action.START_READY"
    const val ACTION_CLOSE_READY = "com.macwap.screenrecorder.action.CLOSE_READY"
    private const val EXTRA_AUDIO = "audio"
    private const val EXTRA_RESULT_CODE = "result_code"
    private const val EXTRA_RESULT_DATA = "result_data"
    private const val EXTRA_MODE = "mode"
    private const val CHANNEL_ID = "recorder"
    private const val SAVED_CHANNEL_ID = "saved"
    private const val NOTIFICATION_ID = 7001
    private const val SAVED_NOTIFICATION_ID = 7002
    private const val SAMPLE_RATE = 44100
    private const val AUDIO_BITRATE = 128_000

    @Volatile
    var isRunning = false
      private set

    /** Screen access is kept from the last recording, so the next one needs no prompt. */
    @Volatile
    var isReady = false
      private set

    @Volatile
    private var readySignature = ""

    /** Video settings that need a new screen capture when they change. File size is changed on the fly. */
    private fun signature(s: RecorderSettings) =
      "${s.resolution}|${s.fps}|${s.orientation}|${s.fullScreenAspect}"

    /** True when the kept screen access can start this recording right away. */
    fun canReuse(settings: RecorderSettings, mode: SessionMode): Boolean =
      isRunning && isReady && mode == SessionMode.RECORD && signature(settings) == readySignature

    fun startReady(context: Context) {
      context.startService(Intent(context, RecorderService::class.java).setAction(ACTION_START_READY))
    }

    fun startIntent(context: Context, resultCode: Int, data: Intent, mode: SessionMode): Intent =
      Intent(context, RecorderService::class.java)
        .setAction(ACTION_START)
        .putExtra(EXTRA_RESULT_CODE, resultCode)
        .putExtra(EXTRA_RESULT_DATA, data)
        .putExtra(EXTRA_MODE, mode.name)

    fun send(context: Context, action: String) {
      if (!isRunning) {
        if (action == ACTION_STOP) RecorderBus.reset()
        return
      }
      context.startService(Intent(context, RecorderService::class.java).setAction(action))
    }

    fun sendAudio(context: Context, mode: AudioMode) {
      if (!isRunning) return
      context.startService(
        Intent(context, RecorderService::class.java).setAction(ACTION_SET_AUDIO).putExtra(EXTRA_AUDIO, mode.name),
      )
    }
  }

  private val main = Handler(Looper.getMainLooper())
  private var settings = RecorderSettings()
  private var mode = SessionMode.RECORD
  private var projection: MediaProjection? = null
  private var stream: StreamBase? = null
  private var drawOverlay: DrawOverlay? = null
  private var chatOverlay: ChatOverlay? = null
  private var shake: ShakeDetector? = null
  private var grab: ScreenGrab? = null
  private var projectionDead = false
  private var usingHevc = false
  /** Bitrate for a recording started on kept screen access, when the file size was changed. */
  private var pendingBitrate: Int? = null
  private var readyReader: ImageReader? = null
  private var readyThread: HandlerThread? = null
  private var rotationDeg = 0
  private var bitrateAdapter: BitrateAdapter? = null
  private var recordFile: File? = null
  private var bubble: FloatingControls? = null
  private var facecam: FacecamWindow? = null
  private var countdownOverlay: CountdownOverlay? = null
  private var countdownRunnable: Runnable? = null
  private var cameraAllowed = false
  private var micAllowed = false
  private var audioSource: AudioSource? = null
  private var currentAudio = AudioMode.NONE
  private var stopping = false

  private var startedAt = 0L
  private var pausedAt = 0L
  private var pausedTotal = 0L
  private var lastNotifiedSecond = -1L

  private val ticker = object : Runnable {
    override fun run() {
      tick()
      main.postDelayed(this, 500)
    }
  }

  /**
   * One callback per screen access. When a kept access is given back for a new one, Android
   * reports the old one as stopped a moment later; that report must not end the new recording.
   */
  private fun projectionCallbackFor(mp: MediaProjection) = object : MediaProjection.Callback() {
    override fun onStop() {
      main.post {
        if (projection !== mp) return@post
        projectionDead = true
        if (isReady) {
          closeReady()
        } else if (!stopping && stream != null) {
          RecorderBus.message("Screen capture was stopped")
          stopSession()
        }
      }
    }
  }

  override fun onCreate() {
    super.onCreate()
    isRunning = true
    createChannels()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    super.onStartCommand(intent, flags, startId)
    when (intent?.action) {
      ACTION_START -> handleStart(intent)
      ACTION_START_READY -> startFromReady()
      ACTION_CLOSE_READY -> if (isReady) closeReady()
      ACTION_STOP -> stopSession()
      ACTION_PAUSE -> pause()
      ACTION_RESUME -> resume()
      ACTION_TOGGLE_FACECAM -> toggleFacecam()
      ACTION_TOGGLE_MIC -> toggleMic()
      ACTION_SET_AUDIO -> {
        val m = runCatching { AudioMode.valueOf(intent.getStringExtra(EXTRA_AUDIO) ?: "") }.getOrNull()
        if (m != null) setAudioSource(m)
      }
      else -> if (stream == null) stopSelf()
    }
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    main.removeCallbacksAndMessages(null)
    removeOverlays()
    shake?.stop()
    shake = null
    grab?.release()
    grab = null
    isReady = false
    releaseReadySurface()
    stream?.let { s ->
      runCatching { if (s.isStreaming) s.stopStream() }
      runCatching { if (s.isRecording) s.stopRecord() }
      runCatching { s.release() }
    }
    stream = null
    runCatching { projection?.stop() }
    projection = null
    isRunning = false
    RecorderBus.reset()
    super.onDestroy()
  }

  // region start

  private fun handleStart(intent: Intent) {
    if (isReady) releaseKept()
    if (stream != null) {
      RecorderBus.message("A recording is already running")
      return
    }
    projectionDead = false
    settings = SettingsRepository(AndroidKeyValueStore(this)).current
    mode = runCatching { SessionMode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: "") }.getOrDefault(SessionMode.RECORD)
    val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
    val data = IntentCompat.getParcelableExtra(intent, EXTRA_RESULT_DATA, Intent::class.java)

    if (settings.audioMode != AudioMode.NONE && !granted(Manifest.permission.RECORD_AUDIO)) {
      settings = settings.copy(audioMode = AudioMode.NONE)
      RecorderBus.message("Microphone permission is off, so this video has no sound")
    }
    val overlaysAllowed = Settings.canDrawOverlays(this)
    // Ask for the camera and mic service types whenever the permission is there,
    // so the facecam and the audio source can be switched on during the session.
    val wantCamera = overlaysAllowed && granted(Manifest.permission.CAMERA)

    if (!goForeground(wantCamera)) {
      fail("Android did not allow the recorder to start")
      return
    }
    if (resultCode != Activity.RESULT_OK || data == null) {
      fail("Screen capture permission was not given")
      return
    }
    val mpm = getSystemService(MediaProjectionManager::class.java)
    val mp = runCatching { mpm.getMediaProjection(resultCode, data) }.getOrNull()
    if (mp == null) {
      fail("Could not start screen capture")
      return
    }
    projection = mp
    RecorderBus.update {
      it.copy(
        status = SessionStatus.STARTING,
        mode = mode,
        isRecording = false,
        liveStatus = LiveStatus.OFF,
        livePlatform = if (mode == SessionMode.RECORD) null else settings.livePlatform,
        elapsedMs = 0,
        bitrateKbps = 0,
        micMuted = false,
        facecamOn = false,
        audioMode = settings.audioMode,
      )
    }

    val s = createStream(mp)
    if (s == null) {
      fail("This phone's encoder can't use these settings. Try a lower resolution or frame rate.")
      return
    }
    stream = s

    if (overlaysAllowed) {
      if (settings.floatingControls) showBubble()
      if (cameraAllowed && settings.facecam) showFacecam()
    }
    if (settings.countdownSec > 0) runCountdown(settings.countdownSec) else begin()
  }

  private fun goForeground(wantCamera: Boolean): Boolean {
    var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
    val withMic = if (granted(Manifest.permission.RECORD_AUDIO)) {
      types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
    } else {
      types
    }
    val withCamera = if (wantCamera) withMic or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else withMic
    val notification = buildNotification("Starting…")
    for (t in listOf(withCamera, withMic, types).distinct()) {
      try {
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, t)
        cameraAllowed = (t and ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA) != 0
        micAllowed = (t and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0
        return true
      } catch (e: Exception) {
        Log.w(TAG, "startForeground with types $t failed", e)
      }
    }
    return false
  }

  private fun createStream(mp: MediaProjection): StreamBase? {
    if (settings.audioMode != AudioMode.NONE && !micAllowed) settings = settings.copy(audioMode = AudioMode.NONE)
    val audio = buildAudio(settings.audioMode, mp)
    audioSource = audio
    currentAudio = settings.audioMode
    val screen = ScreenSource(applicationContext, mp, projectionCallbackFor(mp))
    val extras = if (mode == SessionMode.RECORD) emptyList() else extraTargets()
    val s: StreamBase = if (extras.isNotEmpty()) {
      MultiStream(applicationContext, this, screen, audio).also { ms ->
        extras.forEach { (name, url) ->
          val checker = ExtraChecker(name)
          checker.client = ms.addExtra(name, url, checker)
          checker.stream = ms
        }
      }
    } else {
      GenericStream(applicationContext, this, screen, audio)
    }
    // MediaProjection only sends frames when the screen changes; force a steady frame rate.
    s.getGlInterface().setForceRender(true, settings.fps)
    val rotation = if (settings.orientation == VideoOrientation.PORTRAIT) 90 else 0
    // H.265 makes much smaller files. Live servers expect H.264, so it is used for recordings only.
    var hevc = mode == SessionMode.RECORD && com.macwap.screenrecorder.platform.Codecs.hasHevcEncoder
    for ((w, h) in VideoSize.candidates(this, settings)) {
      var videoOk = false
      if (hevc) {
        videoOk = runCatching {
          s.setVideoCodec(VideoCodec.H265)
          s.prepareVideo(w, h, settings.videoBitrate(hevc = true), settings.fps, 2, rotation)
        }.getOrElse { Log.w(TAG, "H.265 prepareVideo $w x $h failed", it); false }
        if (!videoOk) {
          hevc = false
          runCatching { s.setVideoCodec(VideoCodec.H264) }
        }
      }
      if (!videoOk) {
        val bitrate = if (mode == SessionMode.RECORD) settings.videoBitrate() else liveBitrate()
        videoOk = runCatching {
          s.prepareVideo(w, h, bitrate, settings.fps, 2, rotation)
        }.getOrElse { Log.w(TAG, "prepareVideo $w x $h failed", it); false }
      }
      if (!videoOk) continue
      val audioOk = runCatching {
        s.prepareAudio(SAMPLE_RATE, true, AUDIO_BITRATE, echoCanceler = settings.audioMode == AudioMode.MIC, noiseSuppressor = false)
      }.getOrElse { Log.w(TAG, "prepareAudio failed", it); false }
      if (!audioOk) break
      Log.i(TAG, "Prepared ${w}x$h rotation=$rotation fps=${settings.fps} hevc=$hevc")
      usingHevc = hevc
      outputSize = if (rotation == 90) h to w else w to h
      rotationDeg = rotation
      return s
    }
    runCatching { s.release() }
    return null
  }

  private var outputSize = 720 to 1280

  /** "No sound" still gets a silent track, so the source can be switched during the session. */
  private fun buildAudio(m: AudioMode, mp: MediaProjection): AudioSource = when (m) {
    AudioMode.NONE -> SilenceAudioSource()
    AudioMode.MIC -> MicrophoneSource()
    AudioMode.INTERNAL -> InternalAudioSource(mp)
    AudioMode.MIX -> MixAudioSource(mp)
  }

  private fun runCountdown(seconds: Int) {
    val overlay = if (Settings.canDrawOverlays(this)) CountdownOverlay(this).also { it.show() } else null
    countdownOverlay = overlay
    var left = seconds
    val r = object : Runnable {
      override fun run() {
        if (stopping || stream == null) return
        if (left <= 0) {
          overlay?.remove()
          countdownOverlay = null
          // Give the system a moment to remove the countdown from the screen.
          main.postDelayed({ if (!stopping && stream != null) begin() }, 200)
          return
        }
        overlay?.setNumber(left)
        RecorderBus.update { it.copy(status = SessionStatus.COUNTDOWN, countdown = left) }
        updateNotification("Starting in $left")
        left--
        main.postDelayed(this, 1000)
      }
    }
    countdownRunnable = r
    main.post(r)
  }

  private fun begin() {
    val s = stream ?: return
    runCatching { s.getGlInterface().setForceRender(true, settings.fps) }
    runCatching { s.getGlInterface().clearFilters() }
    try {
      if (mode != SessionMode.LIVE) startRecording(s)
      pendingBitrate?.let { b -> runCatching { s.setVideoBitrateOnFly(b) } }
      pendingBitrate = null
      if (mode != SessionMode.RECORD) startLive(s)
    } catch (e: Exception) {
      Log.e(TAG, "Start failed", e)
      fail("Could not start: ${e.message ?: e.javaClass.simpleName}")
      return
    }
    addWatermark(s)
    startShake()
    grab = ScreenGrab(
      this,
      main,
      gl = { stream?.getGlInterface() },
      rotation = rotationDeg,
      hideBubble = { bubble?.setHidden(it) },
      onDone = { RecorderBus.message(it) },
    )
    if (mode != SessionMode.RECORD && settings.chatOverlay && settings.youtubeChatVideoId() != null) toggleChat()
    startedAt = SystemClock.elapsedRealtime()
    pausedAt = 0
    pausedTotal = 0
    RecorderBus.update {
      it.copy(status = SessionStatus.RUNNING, isRecording = mode != SessionMode.LIVE, countdown = 0)
    }
    main.post(ticker)
    updateNotification()
  }

  private fun startRecording(s: StreamBase) {
    val file = VideoSaver.newRecordingFile(this)
    recordFile = file
    s.startRecord(file.absolutePath, RecordController.RecordTracks.ALL, object : RecordController.Listener {
      override fun onStatusChange(status: RecordController.Status) {
        Log.i(TAG, "Record status $status")
      }

      override fun onError(e: Exception?) {
        Log.e(TAG, "Record error", e)
        main.post { RecorderBus.message("Recording error: ${e?.message ?: "unknown"}") }
      }
    })
  }

  /** Live keeps full quality; the file size presets are for recordings. */
  private fun liveBitrate(): Int = settings.copy(fileSize = com.macwap.screenrecorder.model.FileSize.HIGH).videoBitrate()

  private fun startLive(s: StreamBase) {
    val url = settings.liveUrl() ?: throw IllegalStateException("Stream key is missing")
    bitrateAdapter = BitrateAdapter { bitrate -> stream?.setVideoBitrateOnFly(bitrate) }.apply {
      setMaxBitrate(liveBitrate() + AUDIO_BITRATE)
    }
    s.getStreamClient().setReTries(10)
    RecorderBus.update { it.copy(liveStatus = LiveStatus.CONNECTING) }
    s.startStream(url)
  }

  /** Text and logo are drawn into one picture, so they move and fade together. */
  private fun addWatermark(s: StreamBase) {
    val text = settings.watermark.trim()
    val logo = settings.watermarkImage.takeIf { it.isNotEmpty() }?.let { loadLogo(it) }
    if (text.isEmpty() && logo == null) return
    runCatching {
      val bmp = watermarkBitmap(text, logo) ?: return
      val (outW, outH) = outputSize
      val portrait = outW < outH
      val widthPct = settings.watermarkSize.percent * (if (portrait) 1f else 0.6f) *
        (if (logo != null && text.isEmpty()) 0.7f else 1f)
      val heightPct = widthPct * (bmp.height.toFloat() / bmp.width) * (outW.toFloat() / outH)
      val filter = ImageObjectFilterRender()
      s.getGlInterface().addFilter(filter)
      filter.setImage(bmp)
      filter.alpha = settings.watermarkOpacity.coerceIn(10, 100) / 100f
      filter.setScale(widthPct.coerceIn(3f, 60f), heightPct.coerceIn(1f, 40f))
      filter.setPosition(
        when (settings.watermarkPosition) {
          WatermarkPosition.TOP_LEFT -> TranslateTo.TOP_LEFT
          WatermarkPosition.TOP_RIGHT -> TranslateTo.TOP_RIGHT
          WatermarkPosition.BOTTOM_LEFT -> TranslateTo.BOTTOM_LEFT
          WatermarkPosition.BOTTOM_RIGHT -> TranslateTo.BOTTOM_RIGHT
        },
      )
    }.onFailure { Log.w(TAG, "Watermark failed", it) }
  }

  private fun loadLogo(path: String): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 512 || bounds.outHeight / (sample * 2) >= 512) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
  }.getOrNull()

  private fun watermarkBitmap(text: String, logo: Bitmap?): Bitmap? {
    val h = 128
    val pad = 16
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textSize = 64f
      color = Color.WHITE
      isFakeBoldText = true
      setShadowLayer(6f, 0f, 2f, Color.parseColor("#99000000"))
    }
    val logoW = if (logo != null) (logo.width * (h.toFloat() / logo.height)).toInt().coerceAtLeast(1) else 0
    val textW = if (text.isNotEmpty()) paint.measureText(text).toInt() + pad * 2 else 0
    val gap = if (logo != null && text.isNotEmpty()) pad else 0
    val w = (logoW + gap + textW).coerceAtLeast(1)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    if (text.isNotEmpty()) {
      val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#55000000") }
      val left = (logoW + gap).toFloat()
      c.drawRoundRect(RectF(left, 20f, w.toFloat(), h - 20f), 24f, 24f, bg)
      val y = h / 2f - (paint.descent() + paint.ascent()) / 2f
      c.drawText(text, left + pad, y, paint)
    }
    if (logo != null) {
      c.drawBitmap(logo, null, RectF(0f, 0f, logoW.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
      logo.recycle()
    }
    return out
  }

  private fun startShake() {
    shake?.stop()
    shake = null
    if (!settings.shakeToStop) return
    val d = ShakeDetector(this) { main.post { if (!stopping && stream != null) stopSession() } }
    if (d.start()) shake = d
  }

  /** Main platform first, then the extra ones that have an RTMP address. */
  private fun extraTargets(): List<Pair<String, String>> {
    val primary = settings.liveUrl() ?: return emptyList()
    if (!primary.startsWith("rtmp", ignoreCase = true)) return emptyList()
    return settings.readyExtraPlatforms().mapNotNull { p ->
      settings.liveUrl(p)?.takeIf { it.startsWith("rtmp", ignoreCase = true) }?.let { p.label to it }
    }
  }

  /** Connection events for an extra live server. Problems there don't stop the main live. */
  private inner class ExtraChecker(private val name: String) : ConnectChecker {
    var client: RtmpClient? = null
    var stream: MultiStream? = null

    override fun onConnectionStarted(url: String) = Unit

    override fun onConnectionSuccess() {
      main.post { RecorderBus.message("Also live on $name") }
    }

    override fun onConnectionFailed(reason: String) {
      main.post {
        if (stopping) return@post
        val c = client ?: return@post
        val ms = stream ?: return@post
        if (!ms.retryExtra(c, reason)) RecorderBus.message("Live on $name stopped: $reason")
      }
    }

    override fun onNewBitrate(bitrate: Long) = Unit
    override fun onDisconnect() = Unit

    override fun onAuthError() {
      main.post { RecorderBus.message("$name rejected the stream key") }
    }

    override fun onAuthSuccess() = Unit
  }

  // endregion

  // region controls

  private fun pause() {
    val s = stream ?: return
    if (!s.isRecording || RecorderBus.state.value.status != SessionStatus.RUNNING) return
    s.pauseRecord()
    // While live, the stream keeps going, so the clock keeps running.
    if (mode == SessionMode.RECORD) pausedAt = SystemClock.elapsedRealtime()
    RecorderBus.update { it.copy(status = SessionStatus.PAUSED) }
    bubble?.setPaused(true)
    updateNotification()
  }

  private fun resume() {
    val s = stream ?: return
    if (RecorderBus.state.value.status != SessionStatus.PAUSED) return
    s.resumeRecord()
    if (pausedAt > 0) pausedTotal += SystemClock.elapsedRealtime() - pausedAt
    pausedAt = 0
    RecorderBus.update { it.copy(status = SessionStatus.RUNNING) }
    bubble?.setPaused(false)
    updateNotification()
  }

  private fun toggleFacecam() {
    if (!cameraAllowed) {
      RecorderBus.message("Allow the camera: turn on Facecam in the app, then start again")
      return
    }
    val cam = facecam
    if (cam != null && cam.isShowing) {
      cam.remove()
      facecam = null
    } else {
      showFacecam()
    }
    val on = facecam?.isShowing == true
    RecorderBus.update { it.copy(facecamOn = on) }
    bubble?.setCamera(on)
  }

  private fun toggleMic() {
    val muted = when (val src = audioSource) {
      is MicrophoneSource -> {
        if (src.isMuted()) src.unMute() else src.mute()
        src.isMuted()
      }
      is MixAudioSource -> {
        if (src.isMuted()) src.unMute() else src.mute()
        src.isMuted()
      }
      else -> {
        RecorderBus.message("The mic is not part of this audio source")
        return
      }
    }
    RecorderBus.update { it.copy(micMuted = muted) }
    bubble?.setAudio(currentAudio, muted)
    updateNotification()
  }

  private fun setAudioSource(next: AudioMode) {
    val s = stream ?: return
    val mp = projection ?: return
    if (next == currentAudio) return
    if (next != AudioMode.NONE && !micAllowed) {
      RecorderBus.message("Allow the microphone first, then start again to use ${next.label}")
      return
    }
    val src = buildAudio(next, mp)
    try {
      s.changeAudioSource(src)
    } catch (e: Exception) {
      Log.w(TAG, "changeAudioSource", e)
      runCatching { src.release() }
      RecorderBus.message("Could not switch to ${next.label}")
      return
    }
    audioSource = src
    currentAudio = next
    RecorderBus.update { it.copy(audioMode = next, micMuted = false) }
    bubble?.setAudio(next, muted = false)
    updateNotification()
  }

  private fun stopSession() {
    if (stopping) return
    val s = stream
    if (s == null) {
      countdownRunnable?.let(main::removeCallbacks)
      removeOverlays()
      RecorderBus.reset()
      endService()
      return
    }
    stopping = true
    main.removeCallbacks(ticker)
    countdownRunnable?.let(main::removeCallbacks)
    RecorderBus.update { it.copy(status = SessionStatus.STOPPING) }
    removeOverlays()
    shake?.stop()
    shake = null
    grab?.release()
    grab = null
    // Keep screen access for the next recording when the user wants that.
    val keep = mode == SessionMode.RECORD && settings.keepScreenReady && !projectionDead &&
      s is GenericStream && attachReadySurface(s)
    runCatching { if (s.isStreaming) s.stopStream() }.onFailure { Log.w(TAG, "stopStream", it) }
    val reprepared = runCatching { if (s.isRecording) s.stopRecord() else true }
      .onFailure { Log.w(TAG, "stopRecord", it) }.getOrDefault(false)
    if (keep && reprepared) {
      runCatching { s.getGlInterface().setForceRender(false) }
      runCatching { s.getGlInterface().clearFilters() }
      readySignature = signature(settings)
      isReady = true
    } else {
      isReady = false
      runCatching { s.release() }.onFailure { Log.w(TAG, "release", it) }
      releaseReadySurface()
      runCatching { projection?.stop() }
      stream = null
      projection = null
    }

    val file = recordFile
    recordFile = null
    if (file != null && file.exists() && file.length() > 0) {
      RecorderBus.update { it.copy(status = SessionStatus.SAVING, isRecording = false, liveStatus = LiveStatus.OFF) }
      updateNotification("Saving video…")
      Thread {
        val uri = runCatching { VideoSaver.publish(this, file) }.getOrNull()
        main.post { onSaved(uri, file.name) }
      }.start()
    } else {
      finishStop()
    }
  }

  /** After a stop: either wait, ready for the next recording, or end the service. */
  private fun finishStop() {
    stopping = false
    // Facecam is chosen per recording, so the next one starts without it.
    runCatching {
      val repo = SettingsRepository(AndroidKeyValueStore(this))
      if (repo.current.facecam) repo.update { it.copy(facecam = false) }
    }
    if (isReady) {
      RecorderBus.reset(screenReady = true)
      updateNotification()
    } else {
      RecorderBus.reset()
      endService()
    }
  }

  private fun onSaved(uri: Uri?, name: String) {
    if (uri != null) postSavedNotification(uri, name)
    RecorderBus.update {
      it.copy(
        savedCount = it.savedCount + 1,
        message = if (uri != null) "Saved $name" else "The video could not be added to the gallery",
      )
    }
    finishStop()
  }

  /**
   * MediaProjection stops sending frames when nothing draws them, so a tiny hidden
   * surface keeps the screen source running between recordings.
   */
  private fun attachReadySurface(s: StreamBase): Boolean {
    if (s.isOnPreview) return true
    return runCatching {
      val thread = HandlerThread("ready-surface").also { it.start() }
      val reader = ImageReader.newInstance(64, 64, PixelFormat.RGBA_8888, 2)
      reader.setOnImageAvailableListener({ r -> runCatching { r.acquireLatestImage()?.close() } }, Handler(thread.looper))
      s.startPreview(reader.surface, 64, 64)
      readyReader = reader
      readyThread = thread
      true
    }.getOrElse {
      Log.w(TAG, "Ready surface failed", it)
      releaseReadySurface()
      false
    }
  }

  private fun releaseReadySurface() {
    runCatching { readyReader?.close() }
    readyReader = null
    runCatching { readyThread?.quitSafely() }
    readyThread = null
  }

  /** Starts a new recording on the kept screen access, with no permission prompt. */
  private fun startFromReady() {
    val s = stream
    if (!isReady || s == null || stopping) {
      RecorderBus.message("Tap record again")
      if (stream == null) endService()
      return
    }
    val fresh = SettingsRepository(AndroidKeyValueStore(this)).current
    if (signature(fresh) != readySignature) {
      closeReady()
      RecorderBus.message("Video settings changed. Tap record again.")
      return
    }
    // The file size may have changed since the screen was kept; set it on the running encoder.
    pendingBitrate = fresh.videoBitrate(hevc = usingHevc)
    settings = fresh
    mode = SessionMode.RECORD
    isReady = false
    if (settings.audioMode != AudioMode.NONE && !micAllowed) settings = settings.copy(audioMode = AudioMode.NONE)
    RecorderBus.update {
      it.copy(
        status = SessionStatus.STARTING,
        mode = mode,
        isRecording = false,
        liveStatus = LiveStatus.OFF,
        livePlatform = null,
        elapsedMs = 0,
        bitrateKbps = 0,
        micMuted = false,
        facecamOn = false,
        audioMode = currentAudio,
        screenReady = false,
      )
    }
    if (settings.audioMode != currentAudio) setAudioSource(settings.audioMode)
    if (Settings.canDrawOverlays(this)) {
      if (settings.floatingControls) showBubble()
      if (cameraAllowed && settings.facecam) showFacecam()
    }
    if (settings.countdownSec > 0) runCountdown(settings.countdownSec) else begin()
  }

  /** Gives the screen access back and ends the service. */
  private fun closeReady() {
    releaseKept()
    RecorderBus.reset()
    endService()
  }

  private fun releaseKept() {
    isReady = false
    readySignature = ""
    stream?.let { s -> runCatching { s.release() } }
    stream = null
    releaseReadySurface()
    runCatching { projection?.stop() }
    projection = null
    RecorderBus.update { it.copy(screenReady = false) }
  }

  private fun fail(message: String) {
    Log.w(TAG, message)
    stopping = true
    isReady = false
    removeOverlays()
    shake?.stop()
    shake = null
    releaseReadySurface()
    stream?.let { s ->
      runCatching { if (s.isStreaming) s.stopStream() }
      runCatching { if (s.isRecording) s.stopRecord() }
      runCatching { s.release() }
    }
    stream = null
    runCatching { projection?.stop() }
    projection = null
    recordFile?.let { if (it.length() == 0L) it.delete() }
    recordFile = null
    RecorderBus.reset()
    RecorderBus.message(message)
    endService()
  }

  private fun endService() {
    stopping = false
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun liveEnded(message: String) {
    val s = stream ?: return
    runCatching { if (s.isStreaming) s.stopStream() }
    RecorderBus.update { it.copy(liveStatus = LiveStatus.FAILED) }
    RecorderBus.message(message)
    if (mode == SessionMode.LIVE) stopSession() else updateNotification()
  }

  // endregion

  // region overlays

  private fun showBubble() {
    val b = FloatingControls(this, object : FloatingControls.Listener {
      override fun onPauseResume() {
        if (RecorderBus.state.value.status == SessionStatus.PAUSED) resume() else pause()
      }

      override fun onStop() = stopSession()
      override fun onToggleFacecam() = toggleFacecam()
      override fun onToggleMic() = toggleMic()
      override fun onAudioSource(mode: AudioMode) = setAudioSource(mode)
      override fun onScreenshot() {
        grab?.screenshot() ?: RecorderBus.message("Wait until the recording starts")
      }

      override fun onGif() {
        grab?.gif() ?: RecorderBus.message("Wait until the recording starts")
      }

      override fun onDraw() = toggleDraw()
      override fun onChat() = toggleChat()
    })
    b.show(
      allowPause = mode != SessionMode.LIVE,
      allowCamera = cameraAllowed,
      allowAudio = micAllowed,
      audio = currentAudio,
    )
    b.setCamera(cameraAllowed && settings.facecam)
    b.setChatAvailable(mode != SessionMode.RECORD && settings.youtubeChatVideoId() != null)
    bubble = b
  }

  private fun showFacecam() {
    val f = FacecamWindow(this, this, SettingsRepository(AndroidKeyValueStore(this)).current)
    f.show()
    facecam = f
    RecorderBus.update { it.copy(facecamOn = f.isShowing) }
  }

  private fun toggleDraw() {
    val d = drawOverlay
    if (d != null && d.isShowing) {
      d.remove()
      return
    }
    if (!Settings.canDrawOverlays(this)) {
      RecorderBus.message("Allow display over other apps to draw on screen")
      return
    }
    DrawOverlay(this) { drawOverlay = null }.also {
      drawOverlay = it
      it.show()
    }
  }

  private fun toggleChat() {
    val c = chatOverlay
    if (c != null && c.isShowing) {
      c.remove()
      return
    }
    val id = settings.youtubeChatVideoId()
    if (id == null) {
      RecorderBus.message("Add your YouTube live link in the app to see the chat")
      return
    }
    if (!Settings.canDrawOverlays(this)) return
    ChatOverlay(this, id) { chatOverlay = null }.also {
      chatOverlay = it
      it.show()
    }
  }

  private fun removeOverlays() {
    drawOverlay?.remove()
    drawOverlay = null
    chatOverlay?.remove()
    chatOverlay = null
    bubble?.remove()
    bubble = null
    facecam?.remove()
    facecam = null
    countdownOverlay?.remove()
    countdownOverlay = null
  }

  // endregion

  // region timer + notifications

  private fun elapsedMs(): Long {
    if (startedAt == 0L) return 0
    val now = SystemClock.elapsedRealtime()
    val pausedNow = if (pausedAt > 0) now - pausedAt else 0
    return now - startedAt - pausedTotal - pausedNow
  }

  private fun tick() {
    val ms = elapsedMs()
    RecorderBus.update { it.copy(elapsedMs = ms) }
    val text = formatElapsed(ms)
    bubble?.setTime(text)
    bubble?.setLive(RecorderBus.state.value.liveStatus == LiveStatus.LIVE)
    val second = ms / 1000
    if (second != lastNotifiedSecond) {
      lastNotifiedSecond = second
      updateNotification()
    }
  }

  private fun createChannels() {
    val nm = getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(
      NotificationChannel(CHANNEL_ID, "Recording", NotificationManager.IMPORTANCE_LOW).apply {
        description = "Shows while the screen is being recorded or streamed"
        setShowBadge(false)
      },
    )
    nm.createNotificationChannel(
      NotificationChannel(SAVED_CHANNEL_ID, "Saved videos", NotificationManager.IMPORTANCE_DEFAULT),
    )
  }

  private fun servicePending(action: String, requestCode: Int): PendingIntent =
    PendingIntent.getService(
      this,
      requestCode,
      Intent(this, RecorderService::class.java).setAction(action),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

  private fun buildNotification(text: String? = null): Notification {
    val st = RecorderBus.state.value
    val title = when {
      st.liveStatus == LiveStatus.LIVE -> "LIVE on ${st.livePlatform?.label ?: "server"}"
      st.liveStatus == LiveStatus.RECONNECTING -> "Reconnecting…"
      st.status == SessionStatus.PAUSED -> "Recording paused"
      st.isRecording -> "Recording screen"
      st.liveStatus == LiveStatus.CONNECTING -> "Connecting…"
      else -> getString(R.string.app_name)
    }
    val openApp = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    if (isReady && st.status == SessionStatus.IDLE) {
      val record = PendingIntent.getActivity(
        this,
        20,
        Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_QUICK_RECORD)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
      return NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_record)
        .setContentTitle("Ready to record")
        .setContentText("The next recording starts without asking. Close to stop sharing the screen.")
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setContentIntent(openApp)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .addAction(R.drawable.ic_record, "Record", record)
        .addAction(R.drawable.ic_close, "Close", servicePending(ACTION_CLOSE_READY, 21))
        .build()
    }
    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_record)
      .setContentTitle(title)
      .setContentText(text ?: formatElapsed(st.elapsedMs))
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setContentIntent(openApp)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
    if (st.status == SessionStatus.RUNNING || st.status == SessionStatus.PAUSED) {
      if (st.isRecording) {
        if (st.status == SessionStatus.PAUSED) {
          builder.addAction(R.drawable.ic_play, "Resume", servicePending(ACTION_RESUME, 2))
        } else {
          builder.addAction(R.drawable.ic_pause, "Pause", servicePending(ACTION_PAUSE, 1))
        }
      }
      if (currentAudio == AudioMode.MIC || currentAudio == AudioMode.MIX) {
        if (st.micMuted) {
          builder.addAction(R.drawable.ic_mic, "Unmute mic", servicePending(ACTION_TOGGLE_MIC, 4))
        } else {
          builder.addAction(R.drawable.ic_mic_off, "Mute mic", servicePending(ACTION_TOGGLE_MIC, 4))
        }
      }
      builder.addAction(R.drawable.ic_stop, "Stop", servicePending(ACTION_STOP, 3))
    }
    return builder.build()
  }

  private fun updateNotification(text: String? = null) {
    if (!canNotify()) return
    try {
      NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification(text))
    } catch (e: SecurityException) {
      Log.w(TAG, "notify", e)
    }
  }

  private fun postSavedNotification(uri: Uri, name: String) {
    if (!canNotify()) return
    val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4")
      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    val share = Intent.createChooser(
      Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
      "Share video",
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    val notification = NotificationCompat.Builder(this, SAVED_CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_record)
      .setContentTitle("Video saved")
      .setContentText(name)
      .setAutoCancel(true)
      .setContentIntent(PendingIntent.getActivity(this, 10, view, flags))
      .addAction(R.drawable.ic_play, "Play", PendingIntent.getActivity(this, 11, view, flags))
      .addAction(R.drawable.ic_record, "Share", PendingIntent.getActivity(this, 12, share, flags))
      .build()
    try {
      NotificationManagerCompat.from(this).notify(SAVED_NOTIFICATION_ID, notification)
    } catch (e: SecurityException) {
      Log.w(TAG, "notify", e)
    }
  }

  private fun canNotify(): Boolean = NotificationManagerCompat.from(this).areNotificationsEnabled() &&
    granted(Manifest.permission.POST_NOTIFICATIONS, requiredFrom = 33)

  private fun granted(permission: String, requiredFrom: Int = 0): Boolean {
    if (android.os.Build.VERSION.SDK_INT < requiredFrom) return true
    return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
  }

  // endregion

  // region ConnectChecker (called from encoder threads)

  override fun onConnectionStarted(url: String) {
    main.post { RecorderBus.update { it.copy(liveStatus = LiveStatus.CONNECTING) } }
  }

  override fun onConnectionSuccess() {
    main.post {
      RecorderBus.update { it.copy(liveStatus = LiveStatus.LIVE) }
      updateNotification()
    }
  }

  override fun onConnectionFailed(reason: String) {
    main.post {
      val s = stream ?: return@post
      if (stopping) return@post
      if (s.getStreamClient().reTry(5000, reason)) {
        RecorderBus.update { it.copy(liveStatus = LiveStatus.RECONNECTING) }
        updateNotification()
      } else {
        liveEnded("Live stream failed: $reason")
      }
    }
  }

  override fun onNewBitrate(bitrate: Long) {
    val s = stream ?: return
    bitrateAdapter?.adaptBitrate(bitrate, s.getStreamClient().hasCongestion())
    main.post { RecorderBus.update { it.copy(bitrateKbps = bitrate / 1000) } }
  }

  override fun onDisconnect() {
    Log.i(TAG, "Disconnected")
  }

  override fun onAuthError() {
    main.post { liveEnded("The server rejected the stream key") }
  }

  override fun onAuthSuccess() {
    Log.i(TAG, "Auth success")
  }

  // endregion
}
