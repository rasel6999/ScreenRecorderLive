import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(libs.plugins.kotlinJvm)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.composeCompiler)
}

kotlin {
  jvmToolchain(17)
}

// FFmpeg native binaries are picked for the computer that builds the app.
// Build on Windows for the .msi, on a Mac for the .dmg and on Linux for the .deb.
val osName = System.getProperty("os.name").lowercase()
val osArch = System.getProperty("os.arch").lowercase()
val isArm = osArch.contains("aarch64") || osArch.contains("arm")
val nativePlatform = when {
  osName.contains("win") -> "windows-x86_64"
  osName.contains("mac") -> if (isArm) "macosx-arm64" else "macosx-x86_64"
  else -> if (isArm) "linux-arm64" else "linux-x86_64"
}

dependencies {
  implementation(projects.shared)
  implementation(compose.desktop.currentOs)
  implementation(libs.kotlinx.coroutines.swing)

  implementation(libs.javacpp)
  implementation(variantOf(libs.javacpp) { classifier(nativePlatform) })
  implementation(libs.ffmpeg)
  // The GPL build includes libx264, which gives the best quality for screen video.
  implementation(variantOf(libs.ffmpeg) { classifier("$nativePlatform-gpl") })
}

compose.desktop {
  application {
    mainClass = "com.macwap.screenrecorder.desktop.MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "ScreenRecorderLive"
      packageVersion = "1.5.0"
      description = "Screen recorder with live streaming to YouTube and Facebook"
      vendor = "macwap"
      includeAllModules = true

      windows {
        menuGroup = "Screen Recorder Live"
        shortcut = true
        upgradeUuid = "4f8d4e2a-5d7b-4b54-9a0b-3f3a6a0d7c11"
      }
      macOS {
        bundleID = "com.macwap.screenrecorder"
        infoPlist {
          extraKeysRawXml = """
            <key>NSMicrophoneUsageDescription</key>
            <string>Records your microphone together with the screen.</string>
          """.trimIndent()
        }
      }
      linux {
        shortcut = true
      }
    }
  }
}
