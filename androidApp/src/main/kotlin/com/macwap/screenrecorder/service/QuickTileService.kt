package com.macwap.screenrecorder.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.macwap.screenrecorder.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Quick Settings tile: tap to start recording, tap again to stop. */
class QuickTileService : TileService() {
  private var scope: CoroutineScope? = null

  override fun onTileAdded() {
    super.onTileAdded()
    TileStatus.set(this, true)
  }

  override fun onTileRemoved() {
    TileStatus.set(this, false)
    super.onTileRemoved()
  }

  override fun onStartListening() {
    super.onStartListening()
    // The system only binds the tile while it is in the panel.
    TileStatus.set(this, true)
    scope = CoroutineScope(Dispatchers.Main + Job()).also { s ->
      RecorderBus.state.onEach { refresh(it.isActive) }.launchIn(s)
    }
  }

  override fun onStopListening() {
    scope?.cancel()
    scope = null
    super.onStopListening()
  }

  override fun onClick() {
    super.onClick()
    if (RecorderBus.state.value.isActive) {
      RecorderService.send(this, RecorderService.ACTION_STOP)
      return
    }
    val intent = Intent(this, MainActivity::class.java)
      .setAction(MainActivity.ACTION_QUICK_RECORD)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    if (Build.VERSION.SDK_INT >= 34) {
      val pending = PendingIntent.getActivity(
        this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
      startActivityAndCollapse(pending)
    } else {
      @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
      startActivityAndCollapse(intent)
    }
  }

  private fun refresh(active: Boolean) {
    val tile = qsTile ?: return
    tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    tile.subtitle = if (active) "Tap to stop" else null
    tile.updateTile()
  }
}
