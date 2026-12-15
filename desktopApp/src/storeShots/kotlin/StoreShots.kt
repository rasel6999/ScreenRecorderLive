// Renders Microsoft Store screenshots of the real app UI, without a screen: ./gradlew :desktopApp:storeShots
package com.macwap.screenrecorder.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.data.KeyValueStore
import com.macwap.screenrecorder.data.RecorderEngine
import com.macwap.screenrecorder.data.SettingsRepository
import com.macwap.screenrecorder.model.ThemeMode
import com.macwap.screenrecorder.ui.App
import java.awt.AlphaComposite
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

private class MemoryStore : KeyValueStore {
  private val m = mutableMapOf<String, Any>()
  override fun getString(key: String, default: String) = m[key] as? String ?: default
  override fun putString(key: String, value: String) { m[key] = value }
  override fun getInt(key: String, default: Int) = m[key] as? Int ?: default
  override fun putInt(key: String, value: Int) { m[key] = value }
  override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
  override fun putBoolean(key: String, value: Boolean) { m[key] = value }
}

private const val W = 480
private const val H = 860
private const val D = 2f

fun main(args: Array<String>) {
  val out = File(args.firstOrNull() ?: "store-shots").apply { mkdirs() }
  val tmp = kotlin.io.path.createTempDirectory("shots").toFile()
  val ffmpeg = FfmpegBinaries()
  shoot(out, "1-home-light", ThemeMode.LIGHT, ffmpeg, tmp, clickAt = null,
    "Record your screen", "Full HD at 60 fps, with sound and your webcam")
  shoot(out, "2-home-dark", ThemeMode.DARK, ffmpeg, tmp, clickAt = null,
    "Go live on YouTube and Facebook", "Stream and record at the same time")
  shoot(out, "3-settings", ThemeMode.LIGHT, ffmpeg, tmp, clickAt = Offset(400f, 830f),
    "Make it yours", "Facecam shape, logo, countdown and shortcuts")
  kotlin.system.exitProcess(0)
}

private fun shoot(
  out: File, name: String, theme: ThemeMode, ffmpeg: FfmpegBinaries, folder: File, clickAt: Offset?,
  title: String, subtitle: String,
) {
  val settings = SettingsRepository(MemoryStore())
  settings.update { it.copy(themeMode = theme) }
  val real = DesktopRecorderEngine(ffmpeg, folder, settings)
  // Shows what the Windows app shows.
  val engine = object : RecorderEngine by real {
    override val capabilities = real.capabilities.copy(
      platformName = "Windows",
      notes = "Computer sound needs \"Stereo Mix\" turned on in Sound settings, or a virtual cable such as VB-CABLE.",
    )
    override val shortcutHints = listOf(
      "Screenshot" to "Ctrl+Alt+S", "Start or stop recording" to "Ctrl+Alt+R", "Pause or resume" to "Ctrl+Alt+P",
    )
  }
  val services = AppServices(engine = engine, settings = settings, library = DesktopVideoLibrary(ffmpeg, folder))
  val scene = ImageComposeScene((W * D).toInt(), (H * D).toInt(), Density(D)) { App(services) }
  var t = 0L
  repeat(30) { scene.render(t); t += 100_000_000L }
  if (clickAt != null) {
    val p = Offset(clickAt.x * D, clickAt.y * D)
    scene.sendPointerEvent(PointerEventType.Press, p)
    scene.sendPointerEvent(PointerEventType.Release, p)
    repeat(30) { scene.render(t); t += 100_000_000L }
  }
  val app = scene.render(t).toComposeImageBitmap().toAwtImage()
  scene.close()
  compose(app, title, subtitle, dark = theme == ThemeMode.DARK).let { ImageIO.write(it, "png", File(out, "$name.png")) }
}

/** 1920x1080: headline on the left, the app window on the right. */
private fun compose(app: BufferedImage, title: String, subtitle: String, dark: Boolean): BufferedImage {
  val img = BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB)
  val g = img.createGraphics()
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
  g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
  g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
  g.paint = if (dark) GradientPaint(0f, 0f, Color(0x14161C), 1920f, 1080f, Color(0x2A1416))
  else GradientPaint(0f, 0f, Color(0xF3F5F9), 1920f, 1080f, Color(0xFFE4E1))
  g.fillRect(0, 0, 1920, 1080)

  val h = 960
  val w = app.width * h / app.height
  val x = 1920 - w - 170
  val y = (1080 - h) / 2
  // Soft shadow
  for (i in 18 downTo 1) {
    g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.018f)
    g.color = Color.BLACK
    g.fill(RoundRectangle2D.Float((x - i).toFloat(), (y - i + 14).toFloat(), (w + 2 * i).toFloat(), (h + 2 * i).toFloat(), 40f + i, 40f + i))
  }
  g.composite = AlphaComposite.SrcOver
  val clip = RoundRectangle2D.Float(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), 36f, 36f)
  g.clip = clip
  g.drawImage(app, x, y, w, h, null)
  g.clip = null

  val text = if (dark) Color(0xF5F6F8) else Color(0x1B2230)
  val dim = if (dark) Color(0xA9B0BC) else Color(0x5E6878)
  g.color = Color(0xF0453B)
  g.font = Font("SansSerif", Font.BOLD, 28)
  g.drawString("SCREEN RECORDER LIVE", 170, 420)
  g.color = text
  g.font = Font("SansSerif", Font.BOLD, 76)
  wrap(g, title, 170, 520, x - 170 - 120, 88)
  g.color = dim
  g.font = Font("SansSerif", Font.PLAIN, 36)
  wrap(g, subtitle, 170, 720, x - 170 - 120, 48)
  g.dispose()
  return img
}

private fun wrap(g: java.awt.Graphics2D, s: String, x: Int, y0: Int, max: Int, lh: Int) {
  var y = y0
  var line = ""
  for (word in s.split(" ")) {
    val t = if (line.isEmpty()) word else "$line $word"
    if (g.fontMetrics.stringWidth(t) > max && line.isNotEmpty()) { g.drawString(line, x, y); y += lh; line = word } else line = t
  }
  if (line.isNotEmpty()) g.drawString(line, x, y)
}
