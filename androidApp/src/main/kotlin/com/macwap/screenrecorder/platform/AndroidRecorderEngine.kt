package com.macwap.screenrecorder.platform

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
import com.macwap.screenrecorder.data.RecorderEngine
import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.PlatformCapabilities
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.service.RecorderBus
import com.macwap.screenrecorder.service.RecorderService
import kotlinx.coroutines.flow.StateFlow

/**
 * Android side of [RecorderEngine]. Starting needs an Activity for permissions and the
 * screen capture dialog, so [requestStart] is supplied by MainActivity.
 */
class AndroidRecorderEngine(
  context: Context,
  private val requestStart: (SessionMode, RecorderSettings) -> Unit,
) : RecorderEngine {
  private val appContext = context.applicationContext

  override val state: StateFlow<RecorderState> = RecorderBus.state

  private val isTv: Boolean =
    appContext.getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

  override val capabilities = PlatformCapabilities(
    platformName = if (isTv) "Android TV" else "Android",
    audioModes = AudioMode.entries.toList(),
    supportsPause = true,
    supportsFacecam = !isTv,
    supportsFloatingControls = true,
    supportsOrientation = true,
    supportsShowTouches = !isTv,
    supportsLiveAudioControls = true,
    notes = if (isTv) {
      "Some TV boxes block screen capture or internal audio. Apps with DRM (Netflix and similar) record as a black screen."
    } else {
      "Internal audio works on Android 10 and newer, only from apps that allow it. Protected apps record as a black screen."
    },
  )

  override fun start(mode: SessionMode, settings: RecorderSettings) = requestStart(mode, settings)

  override fun pause() = RecorderService.send(appContext, RecorderService.ACTION_PAUSE)

  override fun resume() = RecorderService.send(appContext, RecorderService.ACTION_RESUME)

  override fun stop() = RecorderService.send(appContext, RecorderService.ACTION_STOP)

  override fun toggleMic() = RecorderService.send(appContext, RecorderService.ACTION_TOGGLE_MIC)

  override fun toggleFacecam() = RecorderService.send(appContext, RecorderService.ACTION_TOGGLE_FACECAM)

  override fun setAudioSource(mode: AudioMode) = RecorderService.sendAudio(appContext, mode)

  override fun clearMessage() = RecorderBus.update { it.copy(message = null) }

  override fun openShowTouchesSettings() {
    val dev = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
      appContext.startActivity(dev)
      RecorderBus.message("Turn on \"Show taps\" in Developer options")
    } catch (_: Exception) {
      RecorderBus.message("Enable Developer options first: tap Build number 7 times in About phone")
      runCatching {
        appContext.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      }
    }
  }
}
