package com.macwap.screenrecorder.platform

import android.app.StatusBarManager
import android.app.UiModeManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import com.macwap.screenrecorder.R
import com.macwap.screenrecorder.model.QuickTileSupport
import com.macwap.screenrecorder.service.QuickTileService
import com.macwap.screenrecorder.service.TileStatus
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
import com.macwap.screenrecorder.data.RecorderEngine
import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.ImageTarget
import com.macwap.screenrecorder.model.PlatformCapabilities
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.service.RecorderBus
import com.macwap.screenrecorder.service.RecorderService
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Android side of [RecorderEngine]. Starting needs an Activity for permissions and the
 * screen capture dialog, so [requestStart] is supplied by MainActivity.
 */
class AndroidRecorderEngine(
  context: Context,
  private val requestStart: (SessionMode, RecorderSettings) -> Unit,
  private val pickImage: (ImageTarget) -> Unit = {},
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
    supportsHevc = Codecs.hasHevcEncoder,
    supportsImagePick = !isTv,
    supportsScreenTools = !isTv,
    supportsMultiStream = true,
    supportsChatOverlay = !isTv,
    systemSharePrompt = true,
    appVersion = runCatching {
      appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
    }.getOrNull().orEmpty(),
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

  override val quickTileSupport: QuickTileSupport = when {
    isTv -> QuickTileSupport.NONE
    Build.VERSION.SDK_INT >= 33 -> QuickTileSupport.PROMPT
    else -> QuickTileSupport.MANUAL
  }

  override val quickTileAdded: StateFlow<Boolean> = TileStatus.also { it.load(appContext) }.added

  override fun requestAddQuickTile() {
    if (Build.VERSION.SDK_INT < 33) return
    val sbm = appContext.getSystemService(StatusBarManager::class.java) ?: return
    try {
      sbm.requestAddTileService(
        ComponentName(appContext, QuickTileService::class.java),
        appContext.getString(R.string.tile_label),
        Icon.createWithResource(appContext, R.drawable.ic_record),
        appContext.mainExecutor,
      ) { result ->
        when (result) {
          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED,
          -> {
            TileStatus.set(appContext, true)
            RecorderBus.message("\"Record screen\" is now in your quick panel")
          }
          StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> RecorderBus.message("The tile was not added")
          else -> RecorderBus.message("Add it from the quick panel: tap the pencil button, then drag \"Record screen\" up")
        }
      }
    } catch (e: Exception) {
      RecorderBus.message("Add it from the quick panel: tap the pencil button, then drag \"Record screen\" up")
    }
  }

  override fun pickImage(target: ImageTarget) = pickImage.invoke(target)

  override fun releaseScreen() = RecorderService.send(appContext, RecorderService.ACTION_CLOSE_READY)

  override suspend fun loadImage(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(path, bounds)
      var sample = 1
      while (bounds.outWidth / (sample * 2) >= 200 && bounds.outHeight / (sample * 2) >= 200) sample *= 2
      BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()
  }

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
