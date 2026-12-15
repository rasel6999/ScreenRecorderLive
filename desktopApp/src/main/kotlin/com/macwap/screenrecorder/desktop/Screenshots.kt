package com.macwap.screenrecorder.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.MouseInfo
import java.awt.Rectangle
import java.awt.Robot
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.image.BufferedImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import javax.imageio.ImageIO

/** A frozen picture of one screen. [bounds] is in screen points, [image] in real pixels. */
class ScreenGrab(val image: BufferedImage, val bounds: Rectangle)

/** Takes screenshots, lets the user pick an area, and keeps the picture that is open in the editor. */
class ScreenshotController(private val folder: File) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

  private val _hiding = MutableStateFlow(false)
  /** True for a moment while the screen is captured, so our own windows step out of the picture. */
  val hiding: StateFlow<Boolean> = _hiding

  private val _selecting = MutableStateFlow<ScreenGrab?>(null)
  val selecting: StateFlow<ScreenGrab?> = _selecting

  private val _editing = MutableStateFlow<BufferedImage?>(null)
  val editing: StateFlow<BufferedImage?> = _editing

  private val _error = MutableStateFlow<String?>(null)
  val error: StateFlow<String?> = _error

  fun capture() {
    if (_hiding.value || _selecting.value != null) return
    scope.launch {
      _hiding.value = true
      // Long enough for the minimize animation on Windows and macOS.
      delay(400)
      val grab = withContext(Dispatchers.IO) { runCatching { grabScreenUnderMouse() } }
      _hiding.value = false
      grab.onSuccess { _selecting.value = it }
        .onFailure { _error.value = "The screenshot could not be taken: ${it.message}" }
    }
  }

  /** [area] is in screen points inside the grab; null takes the whole screen. */
  fun select(area: Rectangle?) {
    val grab = _selecting.value ?: return
    _selecting.value = null
    val img = grab.image
    if (area == null || area.width < 4 || area.height < 4) {
      _editing.value = img
      return
    }
    val sx = img.width.toDouble() / grab.bounds.width
    val sy = img.height.toDouble() / grab.bounds.height
    val x = (area.x * sx).toInt().coerceIn(0, img.width - 1)
    val y = (area.y * sy).toInt().coerceIn(0, img.height - 1)
    val w = (area.width * sx).toInt().coerceIn(1, img.width - x)
    val h = (area.height * sy).toInt().coerceIn(1, img.height - y)
    _editing.value = copyOf(img.getSubimage(x, y, w, h))
  }

  fun cancelSelect() {
    _selecting.value = null
  }

  fun closeEditor() {
    _editing.value = null
  }

  fun clearError() {
    _error.value = null
  }

  fun save(image: BufferedImage): File {
    folder.mkdirs()
    val name = "Screenshot_" + SimpleDateFormat("yyyyMMdd_HHmmss").format(Date())
    var file = File(folder, "$name.png")
    var n = 2
    while (file.exists()) file = File(folder, "${name}_${n++}.png")
    ImageIO.write(image, "png", file)
    return file
  }

  fun copyToClipboard(image: BufferedImage) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(ImageSelection(image), null)
  }

  fun openFolder() {
    runCatching { java.awt.Desktop.getDesktop().open(folder) }
  }

  private fun grabScreenUnderMouse(): ScreenGrab {
    val device = MouseInfo.getPointerInfo()?.device
      ?: java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
    val bounds = device.defaultConfiguration.bounds
    val shot = Robot().createMultiResolutionScreenCapture(bounds)
    val best = shot.resolutionVariants.maxByOrNull { it.getWidth(null) } ?: error("no picture")
    val image = BufferedImage(best.getWidth(null), best.getHeight(null), BufferedImage.TYPE_INT_RGB)
    image.createGraphics().apply { drawImage(best, 0, 0, null); dispose() }
    return ScreenGrab(image, bounds)
  }

  private fun copyOf(src: BufferedImage): BufferedImage {
    val out = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_RGB)
    out.createGraphics().apply { drawImage(src, 0, 0, null); dispose() }
    return out
  }

  private class ImageSelection(private val image: java.awt.Image) : Transferable {
    override fun getTransferDataFlavors() = arrayOf(DataFlavor.imageFlavor)
    override fun isDataFlavorSupported(flavor: DataFlavor) = flavor == DataFlavor.imageFlavor
    override fun getTransferData(flavor: DataFlavor): Any = image
  }

  companion object {
    fun picturesFolder(): File {
      val home = File(System.getProperty("user.home"))
      val base = File(home, "Pictures")
      return File(if (base.isDirectory) base else home, "ScreenRecorderLive")
    }
  }
}
