package com.macwap.screenrecorder.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import java.awt.BasicStroke
import java.awt.Cursor
import java.awt.Font
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val Bg = Color(0xFF111318)
private val Bar = Color(0xFF1B1F27)
private val Chip = Color(0xFF262B35)
private val Accent = Color(0xFFF0453B)
private val TextDim = Color(0xFF9AA3B2)
private val Swatches = listOf(
  Color(0xFFF0453B), Color(0xFFFFB020), Color(0xFF22C55E),
  Color(0xFF3B82F6), Color(0xFFFFFFFF), Color(0xFF111111),
)

private enum class Tool(val label: String) { PEN("Pen"), MARKER("Marker"), ARROW("Arrow"), BOX("Box"), TEXT("Text"), BLUR("Blur") }

/** Everything is kept in picture pixels, so the saved file matches what is on screen. */
private sealed interface Mark {
  data class Line(val points: List<Offset>, val color: Color, val width: Float, val marker: Boolean) : Mark
  data class Arrow(val from: Offset, val to: Offset, val color: Color, val width: Float) : Mark
  data class Box(val from: Offset, val to: Offset, val color: Color, val width: Float) : Mark
  data class Label(val at: Offset, val text: String, val color: Color, val size: Float) : Mark
  data class Blur(val from: Offset, val to: Offset, val pixels: BufferedImage, val preview: ImageBitmap) : Mark
}

@Composable
fun ScreenshotEditor(image: BufferedImage, controller: ScreenshotController) {
  val screen = remember { java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
  val windowState = rememberWindowState(
    position = WindowPosition(Alignment.Center),
    width = (screen.width * 0.82f).dp,
    height = (screen.height * 0.86f).dp,
  )
  Window(
    onCloseRequest = { controller.closeEditor() },
    title = "Screenshot editor",
    state = windowState,
  ) {
    LaunchedEffect(Unit) { window.toFront() }
    EditorContent(image, controller)
  }
}

@Composable
private fun EditorContent(image: BufferedImage, controller: ScreenshotController) {
  val base = remember(image) { image.toComposeImageBitmap() }
  // Line widths grow with the picture so they look the same on a 4K grab and a small one.
  val unit = remember(image) { max(1f, max(image.width, image.height) / 1400f) }
  val marks = remember(image) { mutableStateListOf<Mark>() }
  val redo = remember(image) { mutableStateListOf<Mark>() }
  var tool by remember { mutableStateOf(Tool.ARROW) }
  var color by remember { mutableStateOf(Swatches[0]) }
  var thick by remember { mutableStateOf(2) }
  var draft by remember { mutableStateOf<Mark?>(null) }
  var typingAt by remember { mutableStateOf<Offset?>(null) }
  var typed by remember { mutableStateOf("") }
  var status by remember { mutableStateOf<String?>(null) }
  val focus = remember { FocusRequester() }
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current.density

  fun width() = unit * when (thick) { 1 -> 3f; 2 -> 6f; else -> 11f }
  fun textSize() = unit * when (thick) { 1 -> 22f; 2 -> 34f; else -> 52f }
  fun add(m: Mark) { marks.add(m); redo.clear() }
  fun commitText() {
    val at = typingAt
    if (at != null && typed.isNotBlank()) add(Mark.Label(at, typed.trim(), color, textSize()))
    typingAt = null
    typed = ""
  }
  fun undo() { if (marks.isNotEmpty()) redo.add(marks.removeAt(marks.lastIndex)) }
  fun redoOne() { if (redo.isNotEmpty()) marks.add(redo.removeAt(redo.lastIndex)) }
  fun copy() {
    commitText()
    runCatching { controller.copyToClipboard(render(image, marks)) }
      .onSuccess { status = "Copied. Paste it anywhere with Ctrl+V." }
      .onFailure { status = "Could not copy: ${it.message}" }
  }
  fun save() {
    commitText()
    runCatching { controller.save(render(image, marks)) }
      .onSuccess { status = "Saved ${it.name}" }
      .onFailure { status = "Could not save: ${it.message}" }
  }

  LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

  Column(
    Modifier.fillMaxSize().background(Bg).focusRequester(focus).onPreviewKeyEvent { e ->
      if (e.type != KeyEventType.KeyDown || typingAt != null) return@onPreviewKeyEvent false
      val cmd = e.isCtrlPressed || e.isMetaPressed
      when {
        cmd && e.key == Key.Z && e.isShiftPressed -> { redoOne(); true }
        cmd && e.key == Key.Z -> { undo(); true }
        cmd && e.key == Key.Y -> { redoOne(); true }
        cmd && e.key == Key.C -> { copy(); true }
        cmd && e.key == Key.S -> { save(); true }
        else -> false
      }
    },
  ) {
    // Toolbar
    Row(
      Modifier.fillMaxWidth().background(Bar).padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Tool.entries.forEach { t ->
        ToolButton(t, selected = tool == t) { commitText(); tool = t }
      }
      Divider()
      Swatches.forEach { c ->
        Box(
          Modifier.size(24.dp).clip(CircleShape).background(c)
            .border(if (c == color) 3.dp else 1.dp, if (c == color) Color.White else Color(0x44FFFFFF), CircleShape)
            .clickable { color = c },
        )
      }
      Divider()
      listOf(1, 2, 3).forEach { t ->
        Box(
          Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(if (thick == t) Chip else Color.Transparent)
            .clickable { thick = t },
          contentAlignment = Alignment.Center,
        ) {
          Box(Modifier.size((4 + t * 4).dp).clip(CircleShape).background(Color.White))
        }
      }
      Divider()
      BarButton("Undo", enabled = marks.isNotEmpty()) { undo() }
      BarButton("Redo", enabled = redo.isNotEmpty()) { redoOne() }
      Spacer(Modifier.weight(1f))
      BarButton("Copy") { copy() }
      BarButton("Save", primary = true) { save() }
    }

    // Picture
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
      val boxW = constraints.maxWidth.toFloat()
      val boxH = constraints.maxHeight.toFloat()
      val s = min(boxW / image.width, boxH / image.height)
      val ox = (boxW - image.width * s) / 2f
      val oy = (boxH - image.height * s) / 2f
      fun toImage(p: Offset) = Offset(
        ((p.x - ox) / s).coerceIn(0f, image.width.toFloat()),
        ((p.y - oy) / s).coerceIn(0f, image.height.toFloat()),
      )

      Canvas(
        Modifier.fillMaxSize()
          .pointerHoverIcon(PointerIcon(Cursor(if (tool == Tool.TEXT) Cursor.TEXT_CURSOR else Cursor.CROSSHAIR_CURSOR)))
          .pointerInput(tool, color, thick, s, ox, oy) {
            if (tool == Tool.TEXT) {
              detectTapGestures { p ->
                commitText()
                typingAt = toImage(p)
              }
            } else {
              detectDragGestures(
                onDragStart = { p ->
                  val a = toImage(p)
                  draft = when (tool) {
                    Tool.PEN -> Mark.Line(listOf(a), color, width(), marker = false)
                    Tool.MARKER -> Mark.Line(listOf(a), color, width() * 3f, marker = true)
                    Tool.ARROW -> Mark.Arrow(a, a, color, width())
                    Tool.BOX -> Mark.Box(a, a, color, width())
                    else -> Mark.Box(a, a, Color.White, unit * 2f)
                  }
                },
                onDrag = { change, _ ->
                  val p = toImage(change.position)
                  draft = when (val d = draft) {
                    is Mark.Line -> d.copy(points = d.points + p)
                    is Mark.Arrow -> d.copy(to = p)
                    is Mark.Box -> d.copy(to = p)
                    else -> d
                  }
                },
                onDragEnd = {
                  val d = draft
                  draft = null
                  when {
                    d == null -> Unit
                    tool == Tool.BLUR && d is Mark.Box -> pixelate(image, d.from, d.to, unit)?.let(::add)
                    d is Mark.Arrow && (d.to - d.from).getDistance() < 4f -> Unit
                    d is Mark.Box && (abs(d.to.x - d.from.x) < 3f || abs(d.to.y - d.from.y) < 3f) -> Unit
                    else -> add(d)
                  }
                },
                onDragCancel = { draft = null },
              )
            }
          },
      ) {
        drawImage(
          base,
          dstOffset = IntOffset(ox.roundToInt(), oy.roundToInt()),
          dstSize = IntSize((image.width * s).roundToInt(), (image.height * s).roundToInt()),
        )
        translate(ox, oy) {
          scale(s, s, pivot = Offset.Zero) {
            marks.forEach { drawMark(it, measurer, density) }
            draft?.let {
              if (tool == Tool.BLUR && it is Mark.Box) {
                drawRect(
                  Color.White, it.from.min(it.to), (it.to - it.from).absSize(),
                  style = Stroke(it.width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * unit, 8f * unit))),
                )
              } else {
                drawMark(it, measurer, density)
              }
            }
          }
        }
      }

      val at = typingAt
      if (at != null) {
        val field = remember { FocusRequester() }
        LaunchedEffect(at) { runCatching { field.requestFocus() } }
        BasicTextField(
          value = typed,
          onValueChange = { typed = it },
          singleLine = true,
          cursorBrush = SolidColor(color),
          textStyle = TextStyle(color = color, fontSize = (textSize() * s / density).sp, fontWeight = FontWeight.Bold),
          modifier = Modifier
            .offset { IntOffset((ox + at.x * s).roundToInt(), (oy + at.y * s).roundToInt()) }
            .widthIn(min = 80.dp)
            .border(1.dp, Color(0x88FFFFFF), RoundedCornerShape(4.dp))
            .focusRequester(field)
            .onPreviewKeyEvent { e ->
              when {
                e.type != KeyEventType.KeyDown -> false
                e.key == Key.Enter -> { commitText(); runCatching { focus.requestFocus() }; true }
                e.key == Key.Escape -> { typingAt = null; typed = ""; runCatching { focus.requestFocus() }; true }
                else -> false
              }
            },
        )
      }
    }

    // Status
    Row(
      Modifier.fillMaxWidth().background(Bar).padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        status ?: "${image.width} × ${image.height}  ·  Ctrl+Z undo  ·  Ctrl+C copy  ·  Ctrl+S save",
        color = TextDim,
        fontSize = 12.sp,
        modifier = Modifier.weight(1f),
      )
      Text(
        "Open folder",
        color = Accent,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { controller.openFolder() }.padding(6.dp),
      )
    }
  }
}

@Composable
private fun Divider() {
  Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(26.dp).background(Color(0x33FFFFFF)))
}

@Composable
private fun BarButton(text: String, enabled: Boolean = true, primary: Boolean = false, onClick: () -> Unit) {
  Text(
    text,
    color = if (enabled) Color.White else Color(0x55FFFFFF),
    fontSize = 13.sp,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (primary) Accent else Chip)
      .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
  )
}

@Composable
private fun ToolButton(tool: Tool, selected: Boolean, onClick: () -> Unit) {
  Row(
    Modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) Accent else Chip)
      .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Canvas(Modifier.size(16.dp)) { drawToolIcon(tool) }
    Spacer(Modifier.width(6.dp))
    Text(tool.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
  }
}

private fun DrawScope.drawToolIcon(tool: Tool) {
  val w = size.width
  val c = Color.White
  val st = Stroke(w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
  when (tool) {
    Tool.PEN -> drawPath(Path().apply { moveTo(w * .1f, w * .75f); cubicTo(w * .35f, w * .2f, w * .6f, w * .95f, w * .9f, w * .25f) }, c, style = st)
    Tool.MARKER -> drawLine(c.copy(alpha = .6f), Offset(w * .1f, w * .6f), Offset(w * .9f, w * .6f), w * .35f)
    Tool.ARROW -> {
      drawLine(c, Offset(w * .15f, w * .85f), Offset(w * .85f, w * .15f), w * .12f, StrokeCap.Round)
      drawPath(Path().apply { moveTo(w * .4f, w * .15f); lineTo(w * .85f, w * .15f); lineTo(w * .85f, w * .6f) }, c, style = st)
    }
    Tool.BOX -> drawRect(c, Offset(w * .12f, w * .2f), Size(w * .76f, w * .6f), style = st)
    Tool.TEXT -> {
      drawLine(c, Offset(w * .15f, w * .15f), Offset(w * .85f, w * .15f), w * .14f, StrokeCap.Round)
      drawLine(c, Offset(w * .5f, w * .15f), Offset(w * .5f, w * .9f), w * .14f, StrokeCap.Round)
    }
    Tool.BLUR -> {
      val q = w / 3f
      for (i in 0..2) for (j in 0..2) {
        drawRect(c.copy(alpha = if ((i + j) % 2 == 0) .9f else .35f), Offset(i * q, j * q), Size(q, q))
      }
    }
  }
}

private fun Offset.min(o: Offset) = Offset(min(x, o.x), min(y, o.y))
private fun Offset.absSize(): Size = Size(abs(x), abs(y))

private fun DrawScope.drawMark(m: Mark, measurer: androidx.compose.ui.text.TextMeasurer, density: Float) {
  when (m) {
    is Mark.Line -> {
      val path = Path().apply {
        moveTo(m.points.first().x, m.points.first().y)
        m.points.drop(1).forEach { lineTo(it.x, it.y) }
      }
      drawPath(
        path,
        if (m.marker) m.color.copy(alpha = .4f) else m.color,
        style = Stroke(m.width, cap = if (m.marker) StrokeCap.Square else StrokeCap.Round, join = StrokeJoin.Round),
      )
      if (m.points.size == 1) drawCircle(m.color, m.width / 2f, m.points.first())
    }
    is Mark.Arrow -> {
      val (shaft, head) = arrowGeometry(m.from, m.to, m.width)
      drawLine(m.color, m.from, shaft, m.width, StrokeCap.Round)
      drawPath(Path().apply { moveTo(head[0].x, head[0].y); lineTo(head[1].x, head[1].y); lineTo(head[2].x, head[2].y); close() }, m.color)
    }
    is Mark.Box -> drawRect(
      m.color, m.from.min(m.to), (m.to - m.from).absSize(),
      style = Stroke(m.width, join = StrokeJoin.Round),
    )
    is Mark.Label -> drawText(
      measurer, m.text, topLeft = m.at,
      style = TextStyle(color = m.color, fontSize = (m.size / density).sp, fontWeight = FontWeight.Bold),
    )
    is Mark.Blur -> {
      val tl = m.from.min(m.to)
      drawImage(m.preview, dstOffset = IntOffset(tl.x.roundToInt(), tl.y.roundToInt()), dstSize = IntSize(m.preview.width, m.preview.height))
    }
  }
}

/** The end of the shaft and the three corners of the head. */
private fun arrowGeometry(from: Offset, to: Offset, width: Float): Pair<Offset, List<Offset>> {
  val angle = atan2(to.y - from.y, to.x - from.x)
  val len = min(width * 4.5f + 8f, (to - from).getDistance())
  val spread = 0.45f
  val left = Offset(to.x - len * cos(angle - spread), to.y - len * sin(angle - spread))
  val right = Offset(to.x - len * cos(angle + spread), to.y - len * sin(angle + spread))
  val shaft = Offset(to.x - len * 0.7f * cos(angle), to.y - len * 0.7f * sin(angle))
  return shaft to listOf(to, left, right)
}

private fun pixelate(image: BufferedImage, a: Offset, b: Offset, unit: Float): Mark.Blur? {
  val x = min(a.x, b.x).roundToInt().coerceIn(0, image.width - 1)
  val y = min(a.y, b.y).roundToInt().coerceIn(0, image.height - 1)
  val w = abs(a.x - b.x).roundToInt().coerceAtMost(image.width - x)
  val h = abs(a.y - b.y).roundToInt().coerceAtMost(image.height - y)
  if (w < 3 || h < 3) return null
  val block = max(6, (12 * unit).roundToInt())
  val small = BufferedImage(max(1, w / block), max(1, h / block), BufferedImage.TYPE_INT_RGB)
  small.createGraphics().apply {
    setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    drawImage(image.getSubimage(x, y, w, h), 0, 0, small.width, small.height, null)
    dispose()
  }
  val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
  out.createGraphics().apply {
    setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
    drawImage(small, 0, 0, w, h, null)
    dispose()
  }
  return Mark.Blur(Offset(x.toFloat(), y.toFloat()), Offset((x + w).toFloat(), (y + h).toFloat()), out, out.toComposeImageBitmap())
}

/** Draws the marks onto a copy of the picture with Java 2D, for saving and copying. */
private fun render(image: BufferedImage, marks: List<Mark>): BufferedImage {
  val out = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB)
  val g = out.createGraphics()
  g.drawImage(image, 0, 0, null)
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
  g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
  g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
  fun awt(c: Color, alpha: Float = c.alpha) = java.awt.Color(c.copy(alpha = alpha).toArgb(), true)
  for (m in marks) {
    when (m) {
      is Mark.Line -> {
        g.color = awt(m.color, if (m.marker) .4f else 1f)
        g.stroke = BasicStroke(m.width, if (m.marker) BasicStroke.CAP_SQUARE else BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val p = Path2D.Float()
        p.moveTo(m.points.first().x, m.points.first().y)
        m.points.drop(1).forEach { p.lineTo(it.x, it.y) }
        if (m.points.size == 1) p.lineTo(m.points.first().x + .01f, m.points.first().y)
        g.draw(p)
      }
      is Mark.Arrow -> {
        val (shaft, head) = arrowGeometry(m.from, m.to, m.width)
        g.color = awt(m.color)
        g.stroke = BasicStroke(m.width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(java.awt.geom.Line2D.Float(m.from.x, m.from.y, shaft.x, shaft.y))
        val tri = Path2D.Float().apply {
          moveTo(head[0].x, head[0].y); lineTo(head[1].x, head[1].y); lineTo(head[2].x, head[2].y); closePath()
        }
        g.fill(tri)
      }
      is Mark.Box -> {
        g.color = awt(m.color)
        g.stroke = BasicStroke(m.width, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_ROUND)
        val tl = m.from.min(m.to)
        val sz = (m.to - m.from).absSize()
        g.draw(java.awt.geom.Rectangle2D.Float(tl.x, tl.y, sz.width, sz.height))
      }
      is Mark.Label -> {
        g.color = awt(m.color)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, m.size.roundToInt())
        g.drawString(m.text, m.at.x, m.at.y + g.fontMetrics.ascent)
      }
      is Mark.Blur -> {
        val tl = m.from.min(m.to)
        g.drawImage(m.pixels, tl.x.roundToInt(), tl.y.roundToInt(), null)
      }
    }
  }
  g.dispose()
  return out
}
