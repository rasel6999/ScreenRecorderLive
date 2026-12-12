package com.macwap.screenrecorder.desktop

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.data.SettingsRepository
import com.macwap.screenrecorder.ui.App

fun main() {
  val ffmpeg = FfmpegBinaries()
  val folder = DesktopPaths.videosFolder()
  val settings = SettingsRepository(PrefsKeyValueStore())
  val engine = DesktopRecorderEngine(ffmpeg, folder, settings)
  val services = AppServices(
    engine = engine,
    settings = settings,
    library = DesktopVideoLibrary(ffmpeg, folder),
  )
  application {
    val icon = remember { BitmapPainter(useResource("icon.png", ::loadImageBitmap)) }
    Window(
      onCloseRequest = {
        engine.stopBlocking()
        exitApplication()
      },
      title = "Screen Recorder Live",
      icon = icon,
      state = rememberWindowState(width = 480.dp, height = 860.dp),
    ) {
      App(services)
    }

    val state by engine.state.collectAsState()
    val prefs by settings.settings.collectAsState()
    if (state.isActive && prefs.floatingControls) {
      RecordingOverlay(engine, state, icon)
    }
  }
}
