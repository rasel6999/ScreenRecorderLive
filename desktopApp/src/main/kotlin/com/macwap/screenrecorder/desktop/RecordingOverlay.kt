package com.macwap.screenrecorder.desktop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.model.SessionStatus
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.awt.GraphicsEnvironment

private val Pill = Color(0xE61B1F27)
private val Red = Color(0xFFF0453B)
private val Amber = Color(0xFFFFB020)

/** A small always-on-top timer at the top right of the screen while a session runs. */
@Composable
fun RecordingOverlay(engine: DesktopRecorderEngine, state: RecorderState, icon: Painter, onScreenshot: () -> Unit) {
  val width = 296
  val height = 54
  val pos = remember {
    val b = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    WindowPosition((b.x + b.width - width - 18).dp, (b.y + 18).dp)
  }
  val windowState = rememberWindowState(position = pos, width = width.dp, height = height.dp)
  Window(
    onCloseRequest = {},
    title = "Recording",
    icon = icon,
    state = windowState,
    undecorated = true,
    transparent = true,
    resizable = false,
    focusable = false,
    alwaysOnTop = true,
  ) {
    LaunchedEffect(Unit) { excludeFromCapture(window.windowHandle) }
    WindowDraggableArea {
      OverlayPill(engine, state, onScreenshot)
    }
  }
}

@Composable
private fun OverlayPill(engine: DesktopRecorderEngine, state: RecorderState, onScreenshot: () -> Unit) {
  val pulse by rememberInfiniteTransition().animateFloat(
    1f, 0.25f,
    infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
  )
  val paused = state.status == SessionStatus.PAUSED
  val (label, dot) = when {
    state.status == SessionStatus.COUNTDOWN -> "Starting in ${state.countdown}" to Amber
    state.status == SessionStatus.STARTING -> "Starting" to Amber
    state.status == SessionStatus.STOPPING || state.status == SessionStatus.SAVING -> "Saving" to Amber
    paused -> "Paused" to Amber
    state.mode == SessionMode.RECORD -> "REC" to Red
    else -> "LIVE" to Red
  }
  Box(
    Modifier.fillMaxSize().clip(RoundedCornerShape(27.dp)).background(Pill)
      .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(27.dp)),
    contentAlignment = Alignment.CenterStart,
  ) {
    Row(
      Modifier.padding(start = 16.dp, end = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(Modifier.size(10.dp).alpha(if (paused) 1f else pulse).clip(CircleShape).background(dot))
      Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
      Text(
        formatTime(state.elapsedMs),
        color = Color.White,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.width(78.dp),
      )
      Spacer(Modifier.weight(1f))
      Box(
        Modifier.size(36.dp).clip(CircleShape).background(Color(0x33FFFFFF)).clickable(onClick = onScreenshot),
        contentAlignment = Alignment.Center,
      ) {
        androidx.compose.material3.Icon(
          com.macwap.screenrecorder.ui.AppIcons.Screenshot, "Screenshot",
          tint = Color.White, modifier = Modifier.size(18.dp),
        )
      }
      val busy = state.status == SessionStatus.STOPPING || state.status == SessionStatus.SAVING
      if (state.mode == SessionMode.RECORD && !busy) {
        RoundButton(if (paused) "▶" else "❚❚", Color(0x33FFFFFF), enabled = state.status == SessionStatus.RUNNING || paused) {
          if (paused) engine.resume() else engine.pause()
        }
      }
      RoundButton("■", Red, enabled = !busy) { engine.stop() }
    }
  }
}

@Composable
private fun RoundButton(text: String, bg: Color, enabled: Boolean, onClick: () -> Unit) {
  Box(
    Modifier.size(36.dp).clip(CircleShape).background(bg).alpha(if (enabled) 1f else .45f)
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
  }
}

private fun formatTime(ms: Long): String {
  val t = ms / 1000
  val h = t / 3600
  val m = (t / 60) % 60
  val s = t % 60
  return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private interface User32Affinity : Library {
  fun SetWindowDisplayAffinity(hwnd: Pointer, affinity: Int): Boolean
}

/** Windows 10 2004 and later can leave this window out of screen captures, so the timer is not in the video. */
internal fun excludeFromCapture(handle: Long) {
  if (DesktopPaths.os != DesktopOs.WINDOWS || handle == 0L) return
  runCatching {
    val user32 = Native.load("user32", User32Affinity::class.java)
    // WDA_EXCLUDEFROMCAPTURE, with WDA_MONITOR as a fallback on older Windows.
    if (!user32.SetWindowDisplayAffinity(Pointer(handle), 0x11)) user32.SetWindowDisplayAffinity(Pointer(handle), 0x01)
  }
}
