package com.macwap.screenrecorder.model

/** Audio sources, in the same order and wording as One UI's screen recorder. */
enum class AudioMode(val label: String, val detail: String) {
  NONE("No sound", "Records the screen without any audio"),
  INTERNAL("Media sounds", "Sounds from games, videos and apps"),
  MIX("Media sounds and mic", "App sounds plus your voice"),
  MIC("Mic", "Only your voice from the microphone"),
}

enum class FacecamBackground(val label: String) {
  NONE("Default"),
  REMOVE("Remove"),
  BLUR("Blur"),
  COLOR("Color"),
  GRADIENT("Gradient"),
}

enum class FacecamShape(val label: String) { CIRCLE("Circle"), ROUNDED("Rounded"), SQUARE("Square") }

enum class FacecamSize(val label: String, val dp: Int) { SMALL("S", 96), MEDIUM("M", 132), LARGE("L", 180) }

/** Background colours offered for the facecam, as ARGB. */
val FacecamColors: List<Long> = listOf(
  0xFF00B140, // studio green
  0xFF1E88E5,
  0xFF8E24AA,
  0xFFFF7043,
  0xFF212121,
  0xFFFFFFFF,
)

enum class LivePlatform(val label: String, val defaultServer: String, val keyHelp: String) {
  YOUTUBE(
    "YouTube",
    "rtmp://a.rtmp.youtube.com/live2",
    "YouTube Studio > Create > Go live > Stream. Copy the Stream key.",
  ),
  FACEBOOK(
    "Facebook",
    "rtmps://live-api-s.facebook.com:443/rtmp",
    "Facebook > Live video > Streaming software. Copy the Stream key.",
  ),
  CUSTOM(
    "Custom RTMP",
    "",
    "Any RTMP/RTMPS/SRT server. Put the full URL in Server, or server + key.",
  ),
}

enum class SessionMode { RECORD, LIVE, LIVE_AND_RECORD }

enum class VideoOrientation(val label: String) { PORTRAIT("Portrait"), LANDSCAPE("Landscape") }

data class RecorderSettings(
  /** Short side of the video in pixels: 480, 720, 1080 or 1440. */
  val resolution: Int = 720,
  val fps: Int = 30,
  /** Video bitrate in kbps. 0 means automatic. */
  val bitrateKbps: Int = 0,
  val orientation: VideoOrientation = VideoOrientation.PORTRAIT,
  val audioMode: AudioMode = AudioMode.MIX,
  val countdownSec: Int = 3,
  val floatingControls: Boolean = true,
  val facecam: Boolean = false,
  val facecamBackground: FacecamBackground = FacecamBackground.NONE,
  val facecamShape: FacecamShape = FacecamShape.CIRCLE,
  val facecamSize: FacecamSize = FacecamSize.MEDIUM,
  val facecamColor: Long = FacecamColors.first(),
  val facecamMirror: Boolean = true,
  val facecamBorder: Boolean = true,
  val fullScreenAspect: Boolean = true,
  val watermark: String = "",
  val recordWhileLive: Boolean = false,
  val livePlatform: LivePlatform = LivePlatform.YOUTUBE,
  val youtubeServer: String = LivePlatform.YOUTUBE.defaultServer,
  val youtubeKey: String = "",
  val facebookServer: String = LivePlatform.FACEBOOK.defaultServer,
  val facebookKey: String = "",
  val customServer: String = "",
  val customKey: String = "",
) {
  /** Video bitrate in bits per second. */
  fun videoBitrate(): Int {
    if (bitrateKbps > 0) return bitrateKbps * 1000
    val base = when {
      resolution <= 480 -> 1_500_000
      resolution <= 720 -> 4_000_000
      resolution <= 1080 -> 8_000_000
      else -> 14_000_000
    }
    return if (fps >= 50) (base * 1.5).toInt() else base
  }

  fun serverFor(platform: LivePlatform): String = when (platform) {
    LivePlatform.YOUTUBE -> youtubeServer
    LivePlatform.FACEBOOK -> facebookServer
    LivePlatform.CUSTOM -> customServer
  }

  fun keyFor(platform: LivePlatform): String = when (platform) {
    LivePlatform.YOUTUBE -> youtubeKey
    LivePlatform.FACEBOOK -> facebookKey
    LivePlatform.CUSTOM -> customKey
  }

  fun withServer(platform: LivePlatform, value: String): RecorderSettings = when (platform) {
    LivePlatform.YOUTUBE -> copy(youtubeServer = value)
    LivePlatform.FACEBOOK -> copy(facebookServer = value)
    LivePlatform.CUSTOM -> copy(customServer = value)
  }

  fun withKey(platform: LivePlatform, value: String): RecorderSettings = when (platform) {
    LivePlatform.YOUTUBE -> copy(youtubeKey = value)
    LivePlatform.FACEBOOK -> copy(facebookKey = value)
    LivePlatform.CUSTOM -> copy(customKey = value)
  }

  /** Full ingest URL for the selected platform, or null when it is incomplete. */
  fun liveUrl(platform: LivePlatform = livePlatform): String? {
    val server = serverFor(platform).trim()
    val key = keyFor(platform).trim()
    if (server.isEmpty()) return null
    if (key.isEmpty()) return if (platform == LivePlatform.CUSTOM) server else null
    return server.trimEnd('/') + "/" + key
  }
}

data class PlatformCapabilities(
  val platformName: String,
  val audioModes: List<AudioMode>,
  val supportsPause: Boolean,
  val supportsFacecam: Boolean,
  val supportsFloatingControls: Boolean,
  val supportsOrientation: Boolean,
  val supportsShowTouches: Boolean,
  val supportsCountdown: Boolean = true,
  /** Mic mute and audio source switching while a session runs. */
  val supportsLiveAudioControls: Boolean = false,
  val notes: String = "",
)

/** How the app can put its "Record screen" button in the quick settings panel. */
enum class QuickTileSupport { NONE, PROMPT, MANUAL }

enum class SessionStatus { IDLE, STARTING, COUNTDOWN, RUNNING, PAUSED, STOPPING, SAVING }

enum class LiveStatus { OFF, CONNECTING, LIVE, RECONNECTING, FAILED }

data class RecorderState(
  val status: SessionStatus = SessionStatus.IDLE,
  val mode: SessionMode? = null,
  val isRecording: Boolean = false,
  val liveStatus: LiveStatus = LiveStatus.OFF,
  val livePlatform: LivePlatform? = null,
  val elapsedMs: Long = 0,
  val countdown: Int = 0,
  val bitrateKbps: Long = 0,
  val micMuted: Boolean = false,
  val facecamOn: Boolean = false,
  val audioMode: AudioMode? = null,
  /** Increases every time a video is saved, so lists can refresh. */
  val savedCount: Int = 0,
  val message: String? = null,
) {
  val isActive: Boolean get() = status != SessionStatus.IDLE
}

data class VideoItem(
  val id: String,
  val name: String,
  val durationMs: Long,
  val sizeBytes: Long,
  val dateText: String,
)
