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
  // Keeps the recording timer window out of the video on Windows.
  implementation("net.java.dev.jna:jna:5.14.0")
  // Global shortcuts: RegisterHotKey on Windows, Carbon hot keys on macOS, X11 on Linux.
  implementation("com.github.tulskiy:jkeymaster:1.3")
  implementation("net.java.dev.jna:jna-platform:5.14.0")

  implementation(libs.javacpp)
  implementation(variantOf(libs.javacpp) { classifier(nativePlatform) })
  implementation(libs.ffmpeg)
  // The GPL build includes libx264, which gives the best quality for screen video.
  implementation(variantOf(libs.ffmpeg) { classifier("$nativePlatform-gpl") })
}

compose.desktop {
  application {
    mainClass = "com.macwap.screenrecorder.desktop.MainKt"

    // Release builds (packageRelease*) shrink the app's Java code with ProGuard.
    buildTypes.release.proguard {
      version.set("7.10.0")
      isEnabled.set(true)
      obfuscate.set(false)
      configurationFiles.from(project.file("proguard-rules.pro"))
    }

    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "ScreenRecorderLive"
      // Every build gets a higher version, so Windows Installer upgrades the old one in place
      // instead of saying "another version of this product is already installed".
      packageVersion = System.getenv("APP_VERSION") ?: "1.6.0"
      description = "Screen recorder with live streaming to YouTube and Facebook"
      vendor = "macwap"
      // Only the Java modules the app uses, instead of the whole JDK.
      modules(
        "java.instrument", "java.management", "java.prefs", "java.naming", "java.logging",
        "jdk.unsupported", "jdk.crypto.ec", "jdk.accessibility",
      )

      windows {
        iconFile.set(project.file("icons/icon.ico"))
        menuGroup = "Screen Recorder Live"
        // Desktop shortcut and Start menu entry. Windows does not let installers pin to the taskbar.
        shortcut = true
        menu = true
        perUserInstall = true
        dirChooser = false
        upgradeUuid = "4f8d4e2a-5d7b-4b54-9a0b-3f3a6a0d7c11"
      }
      macOS {
        bundleID = "com.macwap.screenrecorder"
        iconFile.set(project.file("icons/icon.icns"))
        infoPlist {
          extraKeysRawXml = """
            <key>NSMicrophoneUsageDescription</key>
            <string>Records your microphone together with the screen.</string>
            <key>NSCameraUsageDescription</key>
            <string>Shows your camera in the video as a facecam.</string>
          """.trimIndent()
        }
      }
      linux {
        iconFile.set(project.file("icons/icon.png"))
        shortcut = true
        menuGroup = "AudioVideo"
        appCategory = "AudioVideo"
      }
    }
  }
}

// Store screenshots of the real UI, rendered without a screen: ./gradlew :desktopApp:storeShots
val storeShots by sourceSets.creating {
  kotlin.srcDir("src/storeShots/kotlin")
  compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
  runtimeClasspath += output + compileClasspath + sourceSets.main.get().runtimeClasspath
}
tasks.register<JavaExec>("storeShots") {
  classpath = storeShots.runtimeClasspath
  mainClass.set("com.macwap.screenrecorder.desktop.StoreShotsKt")
  args(rootProject.file("store/windows").absolutePath)
}
