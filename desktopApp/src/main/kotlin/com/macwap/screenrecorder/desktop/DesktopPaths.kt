package com.macwap.screenrecorder.desktop

import java.io.File

enum class DesktopOs { WINDOWS, MAC, LINUX }

object DesktopPaths {
  val os: DesktopOs = System.getProperty("os.name").lowercase().let {
    when {
      it.contains("win") -> DesktopOs.WINDOWS
      it.contains("mac") -> DesktopOs.MAC
      else -> DesktopOs.LINUX
    }
  }

  fun videosFolder(): File {
    val home = File(System.getProperty("user.home"))
    val base = when (os) {
      DesktopOs.MAC -> File(home, "Movies")
      else -> File(home, "Videos")
    }
    return File(if (base.isDirectory) base else home, "ScreenRecorderLive").apply { mkdirs() }
  }

  fun cacheFolder(): File =
    File(System.getProperty("java.io.tmpdir"), "ScreenRecorderLive-thumbs").apply { mkdirs() }

  /** A font for the watermark text, or null if none is found. */
  fun watermarkFont(): File? {
    val candidates = when (os) {
      DesktopOs.WINDOWS -> listOf("C:/Windows/Fonts/arial.ttf", "C:/Windows/Fonts/segoeui.ttf")
      DesktopOs.MAC -> listOf(
        "/System/Library/Fonts/Supplemental/Arial.ttf",
        "/Library/Fonts/Arial.ttf",
        "/System/Library/Fonts/Helvetica.ttc",
      )
      DesktopOs.LINUX -> listOf(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/TTF/DejaVuSans.ttf",
        "/usr/share/fonts/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
      )
    }
    return candidates.map(::File).firstOrNull { it.isFile }
  }
}
