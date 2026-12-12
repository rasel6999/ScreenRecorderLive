package com.macwap.screenrecorder.desktop

import com.tulskiy.keymaster.common.Provider
import javax.swing.KeyStroke
import javax.swing.SwingUtilities

/**
 * Shortcuts that work while another app is in front. Windows uses RegisterHotKey, macOS uses Carbon
 * hot keys (no Accessibility permission needed) and Linux uses X11; Wayland does not allow them.
 */
class GlobalHotkeys {
  private var provider: Provider? = null

  class Binding(val action: String, val stroke: String, val run: () -> Unit)

  /** Ctrl+Alt on every system; on a Mac that is Control+Option. */
  val bindings = mutableListOf<Binding>()

  fun label(stroke: String): String {
    val key = stroke.substringAfterLast(' ').uppercase()
    return if (DesktopPaths.os == DesktopOs.MAC) "⌃⌥$key" else "Ctrl+Alt+$key"
  }

  fun start(vararg list: Binding) {
    bindings += list
    runCatching {
      val p = Provider.getCurrentProvider(false) ?: return
      provider = p
      list.forEach { b ->
        runCatching {
          p.register(KeyStroke.getKeyStroke(b.stroke)) { SwingUtilities.invokeLater { runCatching { b.run() } } }
        }.onFailure { System.err.println("Shortcut ${b.stroke} is not available: ${it.message}") }
      }
    }.onFailure { System.err.println("Global shortcuts are not available: ${it.message}") }
  }

  fun stop() {
    runCatching {
      provider?.reset()
      provider?.stop()
    }
    provider = null
  }
}
