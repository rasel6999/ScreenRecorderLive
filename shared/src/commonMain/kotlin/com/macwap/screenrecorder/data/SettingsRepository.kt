package com.macwap.screenrecorder.data

import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.LivePlatform
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.VideoOrientation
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
      orientation = enumOr(store.getString(K_ORIENT, d.orientation.name), d.orientation),
      audioMode = enumOr(store.getString(K_AUDIO, d.audioMode.name), d.audioMode),
      countdownSec = store.getInt(K_COUNTDOWN, d.countdownSec),
      floatingControls = store.getBoolean(K_BUBBLE, d.floatingControls),
      facecam = store.getBoolean(K_FACECAM, d.facecam),
      fullScreenAspect = store.getBoolean(K_FULL, d.fullScreenAspect),
      watermark = store.getString(K_WATERMARK, d.watermark),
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
    store.putString(K_ORIENT, s.orientation.name)
    store.putString(K_AUDIO, s.audioMode.name)
    store.putInt(K_COUNTDOWN, s.countdownSec)
    store.putBoolean(K_BUBBLE, s.floatingControls)
    store.putBoolean(K_FACECAM, s.facecam)
    store.putBoolean(K_FULL, s.fullScreenAspect)
    store.putString(K_WATERMARK, s.watermark)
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
    const val K_ORIENT = "orientation"
    const val K_AUDIO = "audio_mode"
    const val K_COUNTDOWN = "countdown"
    const val K_BUBBLE = "floating_controls"
    const val K_FACECAM = "facecam"
    const val K_FULL = "full_screen_aspect"
    const val K_WATERMARK = "watermark"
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
