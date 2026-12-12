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
  IMAGE("Image"),
}

/**
 * File size presets. Each one scales the bitrate for the chosen resolution and frame rate.
 * Recording uses H.265 when the phone's encoder has it, which needs about 40% less bitrate
 * than H.264 for the same picture.
 */
enum class FileSize(val label: String, val detail: String, val factor: Double) {
  SMALL("Small", "Smallest file. Text stays readable, fast motion looks a little softer", 0.45),
  MEDIUM("Medium", "Good balance of size and quality", 0.7),
  HIGH("High", "Best quality, biggest file", 1.0),
}

/** Where a picture picked from the gallery is used. */
enum class ImageTarget { FACECAM, WATERMARK }

enum class WatermarkPosition(val label: String) {
  TOP_LEFT("Top left"),
  TOP_RIGHT("Top right"),
  BOTTOM_LEFT("Bottom left"),
  BOTTOM_RIGHT("Bottom right"),
}

/** Logo width as a percent of the video width. */
enum class WatermarkSize(val label: String, val percent: Int) { SMALL("Small", 14), MEDIUM("Medium", 22), LARGE("Large", 32) }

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

enum class ThemeMode(val label: String) { SYSTEM("Auto"), LIGHT("Light"), DARK("Dark") }

enum class VideoOrientation(val label: String) { PORTRAIT("Portrait"), LANDSCAPE("Landscape") }

data class RecorderSettings(
  /** Short side of the video in pixels: 480, 720, 1080 or 1440. */
  val resolution: Int = 720,
  val fps: Int = 30,
  /** Video bitrate in kbps. 0 means automatic. */
  val bitrateKbps: Int = 0,
  val fileSize: FileSize = FileSize.MEDIUM,
  /** Show the options sheet before every recording or live. */
  val askBeforeStart: Boolean = true,
  /** Light, dark, or follow the phone. */
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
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
  /** Path of the picture used by [FacecamBackground.IMAGE]. */
  val facecamImage: String = "",
  val fullScreenAspect: Boolean = true,
  val watermark: String = "",
  /** Path of a logo picture drawn on the video. */
  val watermarkImage: String = "",
  val watermarkPosition: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
  /** 0 to 100. */
  val watermarkOpacity: Int = 80,
  val watermarkSize: WatermarkSize = WatermarkSize.MEDIUM,
  /**
   * Keep screen access after a recording, so the next one starts without asking again.
   * Off unless turned on in Settings: while it is kept, Android shows a sharing sign and
   * some apps behave as if the screen is being shared.
   */
  val keepScreenReady: Boolean = false,
  /** Shake the phone to stop. Off unless turned on in Settings. */
  val shakeToStop: Boolean = false,
  val recordWhileLive: Boolean = false,
  val livePlatform: LivePlatform = LivePlatform.YOUTUBE,
  /** Platforms that get the same live at the same time as [livePlatform]. */
  val extraPlatforms: Set<LivePlatform> = emptySet(),
  /** Show the YouTube live chat on screen, so it is in the video too. */
  val chatOverlay: Boolean = false,
  /** Link or ID of the YouTube live video, for the chat overlay. */
  val youtubeChatLink: String = "",
  val youtubeServer: String = LivePlatform.YOUTUBE.defaultServer,
  val youtubeKey: String = "",
  val facebookServer: String = LivePlatform.FACEBOOK.defaultServer,
  val facebookKey: String = "",
  val customServer: String = "",
  val customKey: String = "",
) {
  /** Video bitrate in bits per second. [hevc] lowers it, since H.265 needs less for the same quality. */
  fun videoBitrate(hevc: Boolean = false): Int {
    if (bitrateKbps > 0) return bitrateKbps * 1000
    val base = when {
      resolution <= 480 -> 1_500_000
      resolution <= 720 -> 4_000_000
      resolution <= 1080 -> 8_000_000
      else -> 14_000_000
    }
    val fpsFactor = if (fps >= 50) 1.5 else if (fps <= 24) 0.85 else 1.0
    val codecFactor = if (hevc) 0.6 else 1.0
    return (base * fpsFactor * fileSize.factor * codecFactor).toInt().coerceAtLeast(500_000)
  }

  /** Bitrate for a given preset, for showing estimates next to each option. */
  fun videoBitrateFor(size: FileSize, hevc: Boolean): Int = copy(fileSize = size, bitrateKbps = 0).videoBitrate(hevc)

  /** Largest expected size of one minute of video, in megabytes. Still screens usually come out smaller. */
  fun megabytesPerMinute(size: FileSize = fileSize, hevc: Boolean = false): Int {
    val bits = videoBitrateFor(size, hevc) + 128_000
    return (bits / 8.0 * 60 / 1_000_000).toInt().coerceAtLeast(1)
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

  /** Extra platforms that have a full address and are not the main one. */
  fun readyExtraPlatforms(): List<LivePlatform> =
    extraPlatforms.filter { it != livePlatform && liveUrl(it) != null }

  /** The YouTube video ID taken from [youtubeChatLink], or null. */
  fun youtubeChatVideoId(): String? {
    val t = youtubeChatLink.trim()
    if (t.isEmpty()) return null
    val patterns = listOf(
      Regex("[?&]v=([A-Za-z0-9_-]{11})"),
      Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
      Regex("/(?:live|shorts|embed)/([A-Za-z0-9_-]{11})"),
      Regex("^([A-Za-z0-9_-]{11})$"),
    )
    for (p in patterns) p.find(t)?.let { return it.groupValues[1] }
    return null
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
  /** Recordings are saved as H.265 (HEVC), which makes smaller files. */
  val supportsHevc: Boolean = false,
  /** A picture from the gallery can be picked as the facecam background. */
  val supportsImagePick: Boolean = false,
  /** Facecam background effects (remove, blur, colour, picture) and dragging the camera around. */
  val supportsFacecamEffects: Boolean = true,
  /** Drawing, screenshots, GIFs, shake to stop and keeping screen access between recordings. */
  val supportsScreenTools: Boolean = false,
  /** A screenshot button with an editor for arrows, boxes, text and blur. */
  val supportsScreenshot: Boolean = false,
  /** Live on more than one platform at the same time. */
  val supportsMultiStream: Boolean = false,
  val supportsChatOverlay: Boolean = false,
  /** The system asks the user to allow screen sharing after our own options sheet. */
  val systemSharePrompt: Boolean = false,
  /** The installed app version, shown under About. */
  val appVersion: String = "",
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
  /** Screen access is still held after a recording, so the next one starts at once. */
  val screenReady: Boolean = false,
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
