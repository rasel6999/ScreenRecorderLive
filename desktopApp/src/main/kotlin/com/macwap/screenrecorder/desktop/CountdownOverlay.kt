package com.macwap.screenrecorder.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionStatus
import java.awt.GraphicsEnvironment

private val Disc = Color(0xD91B1F27)
private val Red = Color(0xFFF0453B)

/**
 * A big round countdown in the middle of the screen. It stays up through "Starting" until the
 * first frame is recorded, so there is no quiet gap between pressing the button and recording.
 */
@Composable
fun CountdownOverlay(state: RecorderState, total: Int, icon: Painter) {
  val box = 240
  val pos = remember {
    val b = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    WindowPosition((b.x + (b.width - box) / 2).dp, (b.y + (b.height - box) / 2).dp)
  }
  Window(
    onCloseRequest = {},
    title = "Starting",
    icon = icon,
    state = rememberWindowState(position = pos, width = box.dp, height = box.dp),
    undecorated = true,
    transparent = true,
    resizable = false,
    focusable = false,
    alwaysOnTop = true,
  ) {
    LaunchedEffect(Unit) { excludeFromCapture(window.windowHandle) }
    val counting = state.status == SessionStatus.COUNTDOWN && state.countdown > 0

    // Each new number pops in: a little bigger and clear, then settles.
    val pop = remember { Animatable(1f) }
    LaunchedEffect(state.countdown, counting) {
      pop.snapTo(1.35f)
      pop.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    val spin by rememberInfiniteTransition().animateFloat(
      0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)),
    )
    val breathe by rememberInfiniteTransition().animateFloat(
      .55f, 1f, infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
    )
    // The ring empties smoothly over the whole countdown, not in one-second jumps.
    val ring = remember { Animatable(1f) }
    LaunchedEffect(state.countdown, counting) {
      if (counting && total > 0) {
        val from = state.countdown.toFloat() / total
        ring.snapTo(from)
        ring.animateTo((state.countdown - 1).toFloat() / total, tween(1000, easing = LinearEasing))
      }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Canvas(Modifier.fillMaxSize()) {
        val stroke = 10.dp.toPx()
        val inset = stroke / 2 + 6.dp.toPx()
        val arc = Size(size.width - inset * 2, size.height - inset * 2)
        drawCircle(Disc, radius = size.minDimension / 2 - 2.dp.toPx())
        drawArc(Color(0x26FFFFFF), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
        if (counting) {
          drawArc(Red, -90f, 360f * ring.value, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        } else {
          drawArc(Red, spin - 90f, 90f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
      }
      if (counting) {
        Text(
          "${state.countdown}",
          color = Color.White,
          fontSize = 96.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.scale(pop.value).alpha((2f - pop.value).coerceIn(0f, 1f)),
        )
      } else {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Canvas(Modifier.alpha(breathe).fillMaxSize(0.12f)) { drawCircle(Red) }
          Text("Starting", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}
