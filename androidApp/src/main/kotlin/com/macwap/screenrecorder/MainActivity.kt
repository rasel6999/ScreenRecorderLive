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
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.macwap.screenrecorder.model.FacecamBackground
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
import java.lang.ref.WeakReference

class MainActivity : ComponentActivity() {

  companion object {
    const val ACTION_QUICK_RECORD = "com.macwap.screenrecorder.action.QUICK_RECORD"
    private var current = WeakReference<MainActivity>(null)
    private var overlayAskedThisSession = false
  }

  private lateinit var settingsRepo: SettingsRepository
  private lateinit var services: AppServices
  private var pendingMode: SessionMode? = null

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
    if (uri != null) saveFacecamImage(uri)
  }

  /** Copies the picked picture into app storage, scaled down, so it keeps working later. */
  private fun saveFacecamImage(uri: Uri) {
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
        filesDir.listFiles { f -> f.name.startsWith("facecam_bg") }?.forEach { it.delete() }
        val file = File(filesDir, "facecam_bg_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        file.absolutePath
      }.getOrNull()
      runOnUiThread {
        if (path == null) {
          RecorderBus.message("Could not open that picture")
        } else {
          settingsRepo.update { it.copy(facecamImage = path, facecamBackground = FacecamBackground.IMAGE) }
        }
      }
    }.start()
  }

  private fun pickFacecamImage() {
    runCatching {
      imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }.onFailure { RecorderBus.message("No photo picker on this device") }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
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
        pickImage = { pickFacecamImage() },
      ),
      settings = settingsRepo,
      library = AndroidVideoLibrary(this) { current.get() },
    )
    setContent { App(services) }
    handleIntent(intent)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    current = WeakReference(this)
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
    if (RecorderBus.state.value.isActive || RecorderService.isRunning) {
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
    pendingMode = mode
    val mpm = getSystemService(MediaProjectionManager::class.java)
    runCatching { captureLauncher.launch(mpm.createScreenCaptureIntent()) }
      .onFailure {
        pendingMode = null
        RecorderBus.message("This device does not allow screen capture")
      }
  }
}
