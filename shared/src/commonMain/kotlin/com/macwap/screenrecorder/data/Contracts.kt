package com.macwap.screenrecorder.data

import androidx.compose.ui.graphics.ImageBitmap
import com.macwap.screenrecorder.model.PlatformCapabilities
import com.macwap.screenrecorder.model.QuickTileSupport
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.model.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Platform screen capture + encoder. Android uses MediaProjection + RootEncoder, desktop uses FFmpeg. */
interface RecorderEngine {
  val state: StateFlow<RecorderState>
  val capabilities: PlatformCapabilities
  fun start(mode: SessionMode, settings: RecorderSettings)
  fun pause()
  fun resume()
  fun stop()
  fun clearMessage()
  fun openShowTouchesSettings() {}
  /** Mute or unmute the microphone while a session runs. */
  fun toggleMic() {}
  /** Show or hide the facecam while a session runs. */
  fun toggleFacecam() {}
  /** Switch the audio source while a session runs. */
  fun setAudioSource(mode: com.macwap.screenrecorder.model.AudioMode) {}

  /** Whether the quick settings tile can be added with a system prompt, by hand, or not at all. */
  val quickTileSupport: QuickTileSupport get() = QuickTileSupport.NONE
  val quickTileAdded: StateFlow<Boolean> get() = NoQuickTile
  /** Shows the system "Add tile?" prompt where the platform has one. */
  fun requestAddQuickTile() {}
}

private val NoQuickTile = MutableStateFlow(false)

interface VideoLibrary {
  suspend fun list(): List<VideoItem>
  suspend fun thumbnail(item: VideoItem): ImageBitmap?
  fun open(item: VideoItem)
  fun share(item: VideoItem)
  suspend fun delete(item: VideoItem): Boolean
  fun openFolder()
  val folderDescription: String
}

/** Tiny key-value storage so settings code can stay in common. */
interface KeyValueStore {
  fun getString(key: String, default: String): String
  fun putString(key: String, value: String)
  fun getInt(key: String, default: Int): Int
  fun putInt(key: String, value: Int)
  fun getBoolean(key: String, default: Boolean): Boolean
  fun putBoolean(key: String, value: Boolean)
}

class AppServices(
  val engine: RecorderEngine,
  val settings: SettingsRepository,
  val library: VideoLibrary,
)
