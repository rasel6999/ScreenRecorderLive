package com.macwap.screenrecorder.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.data.SettingsRepository
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.model.SessionStatus
import com.macwap.screenrecorder.ui.App
import javax.swing.JOptionPane

fun main() {
  val ffmpeg = FfmpegBinaries()
  val folder = DesktopPaths.videosFolder()
  val settings = SettingsRepository(PrefsKeyValueStore())
  val engine = DesktopRecorderEngine(ffmpeg, folder, settings)
  val shots = ScreenshotController(ScreenshotController.picturesFolder())
  val services = AppServices(
    engine = engine,
    settings = settings,
    library = DesktopVideoLibrary(ffmpeg, folder),
  )

  fun toggleRecording() {
    if (engine.state.value.isActive) engine.stop() else engine.start(SessionMode.RECORD, settings.current)
  }
  fun togglePause() {
    val s = engine.state.value
    when (s.status) {
      SessionStatus.PAUSED -> engine.resume()
      SessionStatus.RUNNING -> if (s.mode == SessionMode.RECORD) engine.pause()
      else -> Unit
    }
  }

  val hotkeys = GlobalHotkeys()
  hotkeys.start(
    GlobalHotkeys.Binding("Screenshot", "control alt S") { shots.capture() },
    GlobalHotkeys.Binding("Start or stop recording", "control alt R") { toggleRecording() },
    GlobalHotkeys.Binding("Pause or resume", "control alt P") { togglePause() },
  )
  engine.hotkeyHints = hotkeys.bindings.map { it.action to hotkeys.label(it.stroke) }

  application {
    val icon = remember { BitmapPainter(useResource("icon.png", ::loadImageBitmap)) }
    val state by engine.state.collectAsState()
    val prefs by settings.settings.collectAsState()
    val hiding by shots.hiding.collectAsState()
    val selecting by shots.selecting.collectAsState()
    val editing by shots.editing.collectAsState()
    val shotError by shots.error.collectAsState()
    val mainState = rememberWindowState(width = 480.dp, height = 860.dp)
    // The screenshot button inside the app minimizes the app first, so it is not in the picture.
    engine.onScreenshot = {
      mainState.isMinimized = true
      shots.capture()
    }

    fun quit() {
      engine.stopBlocking()
      hotkeys.stop()
      exitApplication()
    }

    Tray(
      icon = icon,
      tooltip = "Screen Recorder Live",
      onAction = { mainState.isMinimized = false },
      menu = {
        Item("Take screenshot  (${hotkeys.label("S")})", onClick = { shots.capture() })
        Item(
          (if (state.isActive) "Stop recording" else "Start recording") + "  (${hotkeys.label("R")})",
          onClick = { toggleRecording() },
        )
        if (state.status == SessionStatus.RUNNING || state.status == SessionStatus.PAUSED) {
          Item(
            (if (state.status == SessionStatus.PAUSED) "Resume" else "Pause") + "  (${hotkeys.label("P")})",
            onClick = { togglePause() },
          )
        }
        Separator()
        Item("Open Screen Recorder Live", onClick = { mainState.isMinimized = false })
        Item("Open screenshots folder", onClick = { shots.openFolder() })
        Item("Quit", onClick = { quit() })
      },
    )

    Window(
      onCloseRequest = { quit() },
      // The title shows in the taskbar, so the count and the timer can be seen there too.
      title = windowTitle(state),
      icon = icon,
      state = mainState,
      // Steps out of the picture for a moment while a screenshot is taken.
      visible = !hiding,
    ) {
      App(services)
    }

    if (state.isActive && prefs.floatingControls && !hiding) {
      RecordingOverlay(engine, state, icon) { shots.capture() }
    }
    if ((state.status == SessionStatus.COUNTDOWN || state.status == SessionStatus.STARTING) && !hiding) {
      CountdownOverlay(state, settings.current.countdownSec, icon)
    }

    // The app steps aside when a recording starts, so it is not in the video, and comes back once
    // the video is saved.
    val minimizedForRecording = remember { mutableStateOf(false) }
    LaunchedEffect(state.isActive) {
      if (state.isActive && !mainState.isMinimized) {
        mainState.isMinimized = true
        minimizedForRecording.value = true
      } else if (!state.isActive && minimizedForRecording.value) {
        minimizedForRecording.value = false
        mainState.isMinimized = false
      }
    }
    LaunchedEffect(state.status, state.countdown, state.elapsedMs / 1000) { dockBadge(state) }

    selecting?.let { AreaSelector(it, shots) }
    editing?.let { ScreenshotEditor(it, shots) }

    LaunchedEffect(shotError) {
      val msg = shotError ?: return@LaunchedEffect
      shots.clearError()
      JOptionPane.showMessageDialog(null, msg, "Screenshot", JOptionPane.WARNING_MESSAGE)
    }
  }
}

private fun windowTitle(s: com.macwap.screenrecorder.model.RecorderState): String {
  val t = s.elapsedMs / 1000
  val time = if (t >= 3600) "%d:%02d:%02d".format(t / 3600, (t / 60) % 60, t % 60) else "%02d:%02d".format(t / 60, t % 60)
  return when (s.status) {
    SessionStatus.COUNTDOWN -> "Starting in ${s.countdown}… · Screen Recorder Live"
    SessionStatus.STARTING -> "Starting… · Screen Recorder Live"
    SessionStatus.RUNNING -> "● ${if (s.mode == SessionMode.RECORD) "REC" else "LIVE"} $time · Screen Recorder Live"
    SessionStatus.PAUSED -> "❚❚ Paused $time · Screen Recorder Live"
    SessionStatus.STOPPING, SessionStatus.SAVING -> "Saving… · Screen Recorder Live"
    else -> "Screen Recorder Live"
  }
}

/** On a Mac the Dock icon shows the count, then REC. */
private fun dockBadge(s: com.macwap.screenrecorder.model.RecorderState) {
  if (DesktopPaths.os != DesktopOs.MAC) return
  runCatching {
    val bar = java.awt.Taskbar.getTaskbar()
    if (!bar.isSupported(java.awt.Taskbar.Feature.ICON_BADGE_TEXT)) return
    bar.setIconBadge(
      when (s.status) {
        SessionStatus.COUNTDOWN -> "${s.countdown}"
        SessionStatus.RUNNING -> "REC"
        SessionStatus.PAUSED -> "II"
        else -> null
      },
    )
  }
}
