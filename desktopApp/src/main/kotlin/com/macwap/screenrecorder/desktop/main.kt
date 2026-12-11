package com.macwap.screenrecorder.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.data.SettingsRepository
import com.macwap.screenrecorder.ui.App

fun main() {
  val ffmpeg = FfmpegBinaries()
  val folder = DesktopPaths.videosFolder()
  val engine = DesktopRecorderEngine(ffmpeg, folder)
  val services = AppServices(
    engine = engine,
    settings = SettingsRepository(PrefsKeyValueStore()),
    library = DesktopVideoLibrary(ffmpeg, folder),
  )
  application {
    Window(
      onCloseRequest = {
        engine.stopBlocking()
        exitApplication()
      },
      title = "Screen Recorder Live",
      state = rememberWindowState(width = 480.dp, height = 860.dp),
    ) {
      App(services)
    }
  }
}
