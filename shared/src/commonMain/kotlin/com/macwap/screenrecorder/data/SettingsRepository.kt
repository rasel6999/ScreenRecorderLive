package com.macwap.screenrecorder.data

import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.FacecamBackground
import com.macwap.screenrecorder.model.FacecamShape
import com.macwap.screenrecorder.model.FacecamSize
import com.macwap.screenrecorder.model.FileSize
import com.macwap.screenrecorder.model.LivePlatform
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.ThemeMode
import com.macwap.screenrecorder.model.VideoOrientation
import com.macwap.screenrecorder.model.WatermarkPosition
import com.macwap.screenrecorder.model.WatermarkSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(private val store: KeyValueStore) {

  private val _settings = MutableStateFlow(load())
  val settings: StateFlow<RecorderSettings> = _settings.asStateFlow()

  val current: RecorderSettings get() = _settings.value

  fun update(transform: (RecorderSettings) -> RecorderSettings) {
    val next = transform(_settings.value)
    _settings.value = next
    save(next)
  }

  /** Re-read from storage, for values another process or component changed. */
  fun reload() {
    _settings.value = load()
  }

  private fun load(): RecorderSettings {
    val d = RecorderSettings()
    return RecorderSettings(
      resolution = store.getInt(K_RES, d.resolution),
      fps = store.getInt(K_FPS, d.fps),
      bitrateKbps = store.getInt(K_BITRATE, d.bitrateKbps),
      fileSize = enumOr(store.getString(K_FILE_SIZE, d.fileSize.name), d.fileSize),
      askBeforeStart = store.getBoolean(K_ASK, d.askBeforeStart),
      orientation = enumOr(store.getString(K_ORIENT, d.orientation.name), d.orientation),
      audioMode = enumOr(store.getString(K_AUDIO, d.audioMode.name), d.audioMode),
      countdownSec = store.getInt(K_COUNTDOWN, d.countdownSec),
      floatingControls = store.getBoolean(K_BUBBLE, d.floatingControls),
      facecam = store.getBoolean(K_FACECAM, d.facecam),
      facecamBackground = enumOr(store.getString(K_FC_BG, d.facecamBackground.name), d.facecamBackground),
      facecamShape = enumOr(store.getString(K_FC_SHAPE, d.facecamShape.name), d.facecamShape),
      facecamSize = enumOr(store.getString(K_FC_SIZE, d.facecamSize.name), d.facecamSize),
      facecamColor = store.getString(K_FC_COLOR, d.facecamColor.toString()).toLongOrNull() ?: d.facecamColor,
      facecamMirror = store.getBoolean(K_FC_MIRROR, d.facecamMirror),
      facecamBorder = store.getBoolean(K_FC_BORDER, d.facecamBorder),
      facecamImage = store.getString(K_FC_IMAGE, d.facecamImage),
      fullScreenAspect = store.getBoolean(K_FULL, d.fullScreenAspect),
      watermark = store.getString(K_WATERMARK, d.watermark),
      watermarkImage = store.getString(K_WM_IMAGE, d.watermarkImage),
      watermarkPosition = enumOr(store.getString(K_WM_POS, d.watermarkPosition.name), d.watermarkPosition),
      watermarkOpacity = store.getInt(K_WM_OPACITY, d.watermarkOpacity),
      watermarkSize = enumOr(store.getString(K_WM_SIZE, d.watermarkSize.name), d.watermarkSize),
      keepScreenReady = store.getBoolean(K_KEEP_READY, d.keepScreenReady),
      shakeToStop = store.getBoolean(K_SHAKE, d.shakeToStop),
      themeMode = enumOr(store.getString(K_THEME, d.themeMode.name), d.themeMode),
      extraPlatforms = store.getString(K_EXTRA, "").split(',').mapNotNull { n ->
        LivePlatform.entries.firstOrNull { it.name == n }
      }.toSet(),
      chatOverlay = store.getBoolean(K_CHAT, d.chatOverlay),
      youtubeChatLink = store.getString(K_CHAT_LINK, d.youtubeChatLink),
      recordWhileLive = store.getBoolean(K_REC_LIVE, d.recordWhileLive),
      livePlatform = enumOr(store.getString(K_PLATFORM, d.livePlatform.name), d.livePlatform),
      youtubeServer = store.getString(K_YT_SERVER, d.youtubeServer),
      youtubeKey = store.getString(K_YT_KEY, d.youtubeKey),
      facebookServer = store.getString(K_FB_SERVER, d.facebookServer),
      facebookKey = store.getString(K_FB_KEY, d.facebookKey),
      customServer = store.getString(K_CUSTOM_SERVER, d.customServer),
      customKey = store.getString(K_CUSTOM_KEY, d.customKey),
    )
  }

  private fun save(s: RecorderSettings) {
    store.putInt(K_RES, s.resolution)
    store.putInt(K_FPS, s.fps)
    store.putInt(K_BITRATE, s.bitrateKbps)
    store.putString(K_FILE_SIZE, s.fileSize.name)
    store.putBoolean(K_ASK, s.askBeforeStart)
    store.putString(K_ORIENT, s.orientation.name)
    store.putString(K_AUDIO, s.audioMode.name)
    store.putInt(K_COUNTDOWN, s.countdownSec)
    store.putBoolean(K_BUBBLE, s.floatingControls)
    store.putBoolean(K_FACECAM, s.facecam)
    store.putString(K_FC_BG, s.facecamBackground.name)
    store.putString(K_FC_SHAPE, s.facecamShape.name)
    store.putString(K_FC_SIZE, s.facecamSize.name)
    store.putString(K_FC_COLOR, s.facecamColor.toString())
    store.putBoolean(K_FC_MIRROR, s.facecamMirror)
    store.putBoolean(K_FC_BORDER, s.facecamBorder)
    store.putString(K_FC_IMAGE, s.facecamImage)
    store.putBoolean(K_FULL, s.fullScreenAspect)
    store.putString(K_WATERMARK, s.watermark)
    store.putString(K_WM_IMAGE, s.watermarkImage)
    store.putString(K_WM_POS, s.watermarkPosition.name)
    store.putInt(K_WM_OPACITY, s.watermarkOpacity)
    store.putString(K_WM_SIZE, s.watermarkSize.name)
    store.putBoolean(K_KEEP_READY, s.keepScreenReady)
    store.putBoolean(K_SHAKE, s.shakeToStop)
    store.putString(K_THEME, s.themeMode.name)
    store.putString(K_EXTRA, s.extraPlatforms.joinToString(",") { it.name })
    store.putBoolean(K_CHAT, s.chatOverlay)
    store.putString(K_CHAT_LINK, s.youtubeChatLink)
    store.putBoolean(K_REC_LIVE, s.recordWhileLive)
    store.putString(K_PLATFORM, s.livePlatform.name)
    store.putString(K_YT_SERVER, s.youtubeServer)
    store.putString(K_YT_KEY, s.youtubeKey)
    store.putString(K_FB_SERVER, s.facebookServer)
    store.putString(K_FB_KEY, s.facebookKey)
    store.putString(K_CUSTOM_SERVER, s.customServer)
    store.putString(K_CUSTOM_KEY, s.customKey)
  }

  private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback

  private companion object {
    const val K_RES = "resolution"
    const val K_FPS = "fps"
    const val K_BITRATE = "bitrate_kbps"
    const val K_FILE_SIZE = "file_size"
    const val K_ASK = "ask_before_start"
    const val K_FC_IMAGE = "facecam_image"
    const val K_ORIENT = "orientation"
    const val K_AUDIO = "audio_mode"
    const val K_COUNTDOWN = "countdown"
    const val K_BUBBLE = "floating_controls"
    const val K_FACECAM = "facecam"
    const val K_FC_BG = "facecam_bg"
    const val K_FC_SHAPE = "facecam_shape"
    const val K_FC_SIZE = "facecam_size"
    const val K_FC_COLOR = "facecam_color"
    const val K_FC_MIRROR = "facecam_mirror"
    const val K_FC_BORDER = "facecam_border"
    const val K_FULL = "full_screen_aspect"
    const val K_WATERMARK = "watermark"
    const val K_WM_IMAGE = "watermark_image"
    const val K_WM_POS = "watermark_position"
    const val K_WM_OPACITY = "watermark_opacity"
    const val K_WM_SIZE = "watermark_size"
    // New key so phones that saved the old "on" default start with it off.
    const val K_KEEP_READY = "keep_screen_ready_v2"
    const val K_SHAKE = "shake_to_stop"
    const val K_THEME = "theme_mode"
    const val K_EXTRA = "extra_platforms"
    const val K_CHAT = "chat_overlay"
    const val K_CHAT_LINK = "youtube_chat_link"
    const val K_REC_LIVE = "record_while_live"
    const val K_PLATFORM = "live_platform"
    const val K_YT_SERVER = "yt_server"
    const val K_YT_KEY = "yt_key"
    const val K_FB_SERVER = "fb_server"
    const val K_FB_KEY = "fb_key"
    const val K_CUSTOM_SERVER = "custom_server"
    const val K_CUSTOM_KEY = "custom_key"
  }
}
