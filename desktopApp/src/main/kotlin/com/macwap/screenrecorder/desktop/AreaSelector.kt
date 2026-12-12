package com.macwap.screenrecorder.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import java.awt.Cursor
import java.awt.Rectangle
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Shows the frozen screen full size; the user drags out the area to keep. */
@Composable
fun AreaSelector(grab: ScreenGrab, controller: ScreenshotController) {
  val b = grab.bounds
  val state = rememberWindowState(
    placement = WindowPlacement.Floating,
    position = WindowPosition(b.x.dp, b.y.dp),
    width = b.width.dp,
    height = b.height.dp,
  )
  val bitmap = remember(grab) { grab.image.toComposeImageBitmap() }
  Window(
    onCloseRequest = { controller.cancelSelect() },
    title = "Select an area",
    state = state,
    undecorated = true,
    resizable = false,
    alwaysOnTop = true,
    onKeyEvent = {
      when {
        it.type != KeyEventType.KeyDown -> false
        it.key == Key.Escape -> { controller.cancelSelect(); true }
        it.key == Key.Enter -> { controller.select(null); true }
        else -> false
      }
    },
  ) {
    LaunchedEffect(Unit) {
      window.toFront()
      window.requestFocus()
    }
    var start by remember { mutableStateOf<Offset?>(null) }
    var end by remember { mutableStateOf<Offset?>(null) }
    val density = LocalDensity.current.density

    Box(
      Modifier.fillMaxSize()
        .pointerHoverIcon(PointerIcon(Cursor(Cursor.CROSSHAIR_CURSOR)))
        .pointerInput(Unit) {
          detectDragGestures(
            onDragStart = { start = it; end = it },
            onDrag = { change, _ -> end = change.position },
            onDragEnd = {
              val s = start
              val e = end
              if (s != null && e != null && abs(s.x - e.x) > 4 && abs(s.y - e.y) > 4) {
                // Pointer positions are in pixels of this window; the grab bounds are in points.
                controller.select(
                  Rectangle(
                    (min(s.x, e.x) / density).roundToInt(),
                    (min(s.y, e.y) / density).roundToInt(),
                    (abs(s.x - e.x) / density).roundToInt(),
                    (abs(s.y - e.y) / density).roundToInt(),
                  ),
                )
              } else {
                start = null; end = null
              }
            },
            onDragCancel = { start = null; end = null },
          )
        }
        .pointerInput(Unit) {
          // A double-click keeps the whole screen.
          detectTapGestures(onDoubleTap = { controller.select(null) })
        },
    ) {
      Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
      Canvas(Modifier.fillMaxSize()) {
        val s = start
        val e = end
        val shade = Color(0x88000000)
        if (s == null || e == null) {
          drawRect(shade)
        } else {
          val r = Rect(Offset(min(s.x, e.x), min(s.y, e.y)), Size(abs(s.x - e.x), abs(s.y - e.y)))
          clipRect(r.left, r.top, r.right, r.bottom, ClipOp.Difference) { drawRect(shade) }
          drawRect(Color.White, r.topLeft, r.size, style = Stroke(2f))
        }
      }
      val s = start
      val e = end
      if (s != null && e != null) {
        Text(
          "${(abs(s.x - e.x) / density * (grab.image.width.toFloat() / grab.bounds.width)).roundToInt()} × " +
            "${(abs(s.y - e.y) / density * (grab.image.height.toFloat() / grab.bounds.height)).roundToInt()}",
          color = Color.White,
          fontSize = 12.sp,
          modifier = Modifier.align(Alignment.TopStart)
            .padding(start = (min(s.x, e.x) / density).dp, top = ((min(s.y, e.y) / density) - 26).coerceAtLeast(4f).dp)
            .clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 3.dp),
        )
      } else {
        Text(
          "Drag to select an area  ·  Enter or double-click for the whole screen  ·  Esc to cancel",
          color = Color.White,
          fontSize = 14.sp,
          modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp)
            .clip(RoundedCornerShape(20.dp)).background(Color(0xDD1B1F27)).padding(horizontal = 18.dp, vertical = 10.dp),
        )
      }
    }
  }
}
