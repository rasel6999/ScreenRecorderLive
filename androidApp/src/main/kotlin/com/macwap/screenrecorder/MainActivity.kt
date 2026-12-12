package com.macwap.screenrecorder

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.macwap.screenrecorder.ui.Palette
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.macwap.screenrecorder.model.FacecamBackground
import com.macwap.screenrecorder.model.ImageTarget
import java.io.File
import androidx.core.content.ContextCompat
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.data.SettingsRepository
import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.platform.AndroidKeyValueStore
import com.macwap.screenrecorder.platform.AndroidRecorderEngine
import com.macwap.screenrecorder.platform.AndroidVideoLibrary
import com.macwap.screenrecorder.service.RecorderBus
import com.macwap.screenrecorder.service.RecorderService
import com.macwap.screenrecorder.ui.App
import com.macwap.screenrecorder.ads.AdBanner
import com.macwap.screenrecorder.ads.Ads
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import java.lang.ref.WeakReference

class MainActivity : ComponentActivity() {

  companion object {
    const val ACTION_QUICK_RECORD = "com.macwap.screenrecorder.action.QUICK_RECORD"
    private const val KEY_PENDING_MODE = "pending_mode"
    private var current = WeakReference<MainActivity>(null)
    private var overlayAskedThisSession = false
  }

  private lateinit var settingsRepo: SettingsRepository
  private lateinit var services: AppServices
  private var pendingMode: SessionMode? = null
  private var imageTarget = ImageTarget.FACECAM

  private val permissionLauncher = registerForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions(),
  ) { results ->
    val mode = pendingMode ?: return@registerForActivityResult
    if (results[Manifest.permission.RECORD_AUDIO] == false) {
      RecorderBus.message("No microphone permission, so the video will have no sound")
    }
    checkOverlayThenCapture(mode)
  }

  private val overlayLauncher = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) {
    pendingMode?.let { requestCapture(it) }
  }

  private val captureLauncher = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    val mode = pendingMode
    pendingMode = null
    val data = result.data
    if (mode == null || result.resultCode != RESULT_OK || data == null) {
      RecorderBus.message("Screen capture was cancelled")
      return@registerForActivityResult
    }
    ContextCompat.startForegroundService(this, RecorderService.startIntent(this, result.resultCode, data, mode))
    moveTaskToBack(true)
  }

  private val imagePicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) saveImage(uri, imageTarget)
  }

  /** Copies the picked picture into app storage, scaled down, so it keeps working later. */
  private fun saveImage(uri: Uri, target: ImageTarget) {
    val prefix = if (target == ImageTarget.WATERMARK) "watermark" else "facecam_bg"
    Thread {
      val path = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 1280 || bounds.outHeight / (sample * 2) >= 1280) sample *= 2
        val bmp = contentResolver.openInputStream(uri)?.use {
          BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@runCatching null
        // A new name each time, so screens showing the old picture refresh.
        filesDir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
        // Logos keep their see-through parts, so they are saved as PNG.
        val png = target == ImageTarget.WATERMARK
        val file = File(filesDir, "${prefix}_${System.currentTimeMillis()}.${if (png) "png" else "jpg"}")
        file.outputStream().use {
          bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it)
        }
        bmp.recycle()
        file.absolutePath
      }.getOrNull()
      runOnUiThread {
        if (path == null) {
          RecorderBus.message("Could not open that picture")
        } else {
          if (target == ImageTarget.WATERMARK) {
            settingsRepo.update { it.copy(watermarkImage = path) }
          } else {
            settingsRepo.update { it.copy(facecamImage = path, facecamBackground = FacecamBackground.IMAGE) }
          }
        }
      }
    }.start()
  }

  private fun pickImage(target: ImageTarget) {
    imageTarget = target
    runCatching {
      imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }.onFailure { RecorderBus.message("No photo picker on this device") }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Android may rebuild this screen while its sharing prompt is open (turning the phone,
    // low memory). Keep the session that was being started, so the answer is not lost.
    pendingMode = savedInstanceState?.getString(KEY_PENDING_MODE)
      ?.let { runCatching { SessionMode.valueOf(it) }.getOrNull() }
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    current = WeakReference(this)
    settingsRepo = SettingsRepository(AndroidKeyValueStore(this))
    services = AppServices(
      engine = AndroidRecorderEngine(
        this,
        requestStart = { mode, settings -> startFlow(mode, settings) },
        pickImage = { target -> pickImage(target) },
      ),
      settings = settingsRepo,
      library = AndroidVideoLibrary(this) { current.get() },
    )
    setContent {
      Column(Modifier.fillMaxSize()) {
        // The banner sits below the app and takes the navigation bar space, so the app does not pad for it twice.
        val bannerOn = Ads.config.collectAsState().value.enabled && Ads.ready.collectAsState().value
        Box(
          Modifier.weight(1f).fillMaxWidth()
            .then(if (bannerOn) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier),
        ) { App(services) }
        AdBanner()
      }
      val recorder by RecorderBus.state.collectAsState()
      LaunchedEffect(recorder.savedCount) { Ads.onSavedCount(recorder.savedCount) }
      // Dark icons on a light look, light icons on a dark one.
      val dark = Palette.isDark
      LaunchedEffect(dark) {
        val t = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
      }
    }
    if (savedInstanceState == null) handleIntent(intent)
    Ads.start(this, coldStart = savedInstanceState == null, showAppOpen = intent?.action != ACTION_QUICK_RECORD)
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    pendingMode?.let { outState.putString(KEY_PENDING_MODE, it.name) }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    current = WeakReference(this)
    Ads.maybeShowInterstitial(this, RecorderBus.state.value.isActive)
  }

  override fun onDestroy() {
    if (current.get() === this) current.clear()
    super.onDestroy()
  }

  private fun handleIntent(intent: Intent?) {
    if (intent?.action == ACTION_QUICK_RECORD) {
      setIntent(Intent(this, MainActivity::class.java))
      if (!RecorderBus.state.value.isActive) services.requestStart(SessionMode.RECORD)
    }
  }

  private fun startFlow(mode: SessionMode, settings: RecorderSettings) {
    if (RecorderBus.state.value.isActive || (RecorderService.isRunning && !RecorderService.isReady)) {
      RecorderBus.message("A recording is already running")
      return
    }
    if (mode != SessionMode.RECORD && settings.liveUrl() == null) {
      RecorderBus.message("Add the server URL and stream key first")
      return
    }
    pendingMode = mode
    val needed = buildList {
      if (settings.audioMode != AudioMode.NONE) add(Manifest.permission.RECORD_AUDIO)
      if (settings.facecam) add(Manifest.permission.CAMERA)
      if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
    if (needed.isNotEmpty()) {
      permissionLauncher.launch(needed.toTypedArray())
    } else {
      checkOverlayThenCapture(mode)
    }
  }

  private fun checkOverlayThenCapture(mode: SessionMode) {
    val s = settingsRepo.current
    val wantsOverlay = s.floatingControls || s.facecam || s.countdownSec > 0
    if (!wantsOverlay || Settings.canDrawOverlays(this) || overlayAskedThisSession) {
      requestCapture(mode)
      return
    }
    overlayAskedThisSession = true
    AlertDialog.Builder(this)
      .setTitle("Allow display over other apps?")
      .setMessage("This shows the floating controls, the countdown and the facecam on top of other apps. You can record without it.")
      .setPositiveButton("Allow") { _, _ ->
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        runCatching { overlayLauncher.launch(intent) }.onFailure { requestCapture(mode) }
      }
      .setNegativeButton("Not now") { _, _ -> requestCapture(mode) }
      .setOnCancelListener { requestCapture(mode) }
      .show()
  }

  private fun requestCapture(mode: SessionMode) {
    // Screen access kept from the last recording: start straight away, no prompt.
    if (RecorderService.canReuse(settingsRepo.current, mode)) {
      pendingMode = null
      RecorderService.startReady(this)
      moveTaskToBack(true)
      return
    }
    pendingMode = mode
    val mpm = getSystemService(MediaProjectionManager::class.java)
    // Android 14 and newer: choose the whole screen for the user, so it is one tap.
    val captureIntent = if (Build.VERSION.SDK_INT >= 34) {
      runCatching {
        mpm.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay())
      }.getOrElse { mpm.createScreenCaptureIntent() }
    } else {
      mpm.createScreenCaptureIntent()
    }
    runCatching { captureLauncher.launch(captureIntent) }
      .onFailure {
        pendingMode = null
        RecorderBus.message("This device does not allow screen capture")
      }
  }
}
