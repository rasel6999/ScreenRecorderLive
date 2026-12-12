package com.macwap.screenrecorder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.model.ThemeMode
import com.macwap.screenrecorder.model.VideoOrientation
import com.macwap.screenrecorder.model.WatermarkPosition
import com.macwap.screenrecorder.model.WatermarkSize
import com.macwap.screenrecorder.model.ImageTarget
import com.macwap.screenrecorder.model.RecorderSettings
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.LaunchedEffect

private enum class SettingsSheet { RESOLUTION, FPS, BITRATE, ORIENTATION, COUNTDOWN, SIZE, WM_POSITION }

@Composable
fun SettingsScreen(services: AppServices, modifier: Modifier = Modifier) {
  val s by services.settings.settings.collectAsState()
  val state by services.engine.state.collectAsState()
  val caps = services.engine.capabilities
  val repo = services.settings
  var sheet by remember { mutableStateOf<SettingsSheet?>(null) }

  Column(
    modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Spacer(Modifier.height(6.dp))
    Column {
      Text("Settings", style = GradientTitle)
      Text(
        if (state.isActive) "Changes apply to the next recording" else "Make every recording look its best",
        color = Palette.TextDim,
        fontSize = 13.sp,
      )
    }

    Column {
      SectionLabel("Appearance")
      GlassCard(padding = 14.dp) {
        Text("Theme", color = Palette.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text("Auto follows your phone's light and dark mode", color = Palette.TextDim, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Segmented(ThemeMode.entries, s.themeMode, { it.label }) { m -> repo.update { it.copy(themeMode = m) } }
      }
    }

    Column {
      SectionLabel("Video")
      GlassCard(padding = 14.dp) {
        SettingValue("Resolution", "${s.resolution}p", AppIcons.Hd) { sheet = SettingsSheet.RESOLUTION }
        SettingValue("Frame rate", "${s.fps} fps", AppIcons.Speed, Palette.Violet) { sheet = SettingsSheet.FPS }
        SettingValue(
          "File size",
          if (s.bitrateKbps > 0) "Custom" else "${s.fileSize.label}, ~${s.megabytesPerMinute(hevc = caps.supportsHevc)} MB/min",
          AppIcons.Folder,
          Palette.Accent,
        ) { sheet = SettingsSheet.SIZE }
        SettingValue(
          "Bitrate",
          if (s.bitrateKbps == 0) "From file size" else "${s.bitrateKbps / 1000.0} Mbps",
          AppIcons.Movie,
          Palette.AccentEnd,
        ) { sheet = SettingsSheet.BITRATE }
        if (caps.supportsOrientation) {
          SettingValue("Orientation", s.orientation.label, AppIcons.ScreenRotation, Color(0xFF38BDF8)) { sheet = SettingsSheet.ORIENTATION }
          SettingSwitch(
            "Fill the screen",
            s.fullScreenAspect,
            subtitle = "Match your screen shape, no black bars",
            icon = AppIcons.Hd,
            tint = Color(0xFF38BDF8),
          ) { v -> repo.update { it.copy(fullScreenAspect = v) } }
        }
      }
    }

    Column {
      SectionLabel("Controls")
      GlassCard(padding = 14.dp) {
        if (caps.supportsCountdown) {
          SettingValue("Countdown", if (s.countdownSec == 0) "Off" else "${s.countdownSec} s", AppIcons.Timer, Palette.Amber) {
            sheet = SettingsSheet.COUNTDOWN
          }
        }
        if (caps.supportsFloatingControls) {
          SettingSwitch(
            "Floating controls",
            s.floatingControls,
            subtitle = if (caps.supportsFacecamEffects) "Pause, mic, sound, camera and stop over any app" else "A small timer with pause and stop at the top right of the screen",
            icon = Icons.Filled.Star,
            tint = Palette.Accent,
          ) { v -> repo.update { it.copy(floatingControls = v) } }
        }
        if (caps.supportsFacecam) {
          SettingSwitch(
            "Facecam at start",
            s.facecam,
            subtitle = if (caps.supportsFacecamEffects) "Open the front camera when recording starts" else "Turn the webcam on when recording starts",
            icon = Icons.Filled.Face,
            tint = Palette.Violet,
          ) { v -> repo.update { it.copy(facecam = v) } }
        }
        SettingSwitch(
          "Options before starting",
          s.askBeforeStart,
          subtitle = "Show sound, file size and facecam choices before every recording",
          icon = AppIcons.Videocam,
          tint = Palette.Accent,
        ) { v -> repo.update { it.copy(askBeforeStart = v) } }
        if (caps.supportsScreenTools) {
          SettingSwitch(
            "Stay ready after recording",
            s.keepScreenReady,
            subtitle = "Keeps screen access, so the next recording starts without asking again. Android shows a screen sharing sign while it is kept.",
            icon = AppIcons.Visibility,
            tint = Palette.Green,
          ) { v ->
            repo.update { it.copy(keepScreenReady = v) }
            if (!v) services.engine.releaseScreen()
          }
          SettingSwitch(
            "Shake to stop",
            s.shakeToStop,
            subtitle = "Shake the phone firmly to stop recording",
            icon = AppIcons.Stop,
            tint = Palette.Accent,
          ) { v -> repo.update { it.copy(shakeToStop = v) } }
        }
        QuickTileSettingRow(services)
        if (caps.supportsShowTouches) {
          SettingValue("Show taps", "Open", AppIcons.TouchApp, Palette.Green) { services.engine.openShowTouchesSettings() }
        }
      }
    }

    Column {
      SectionLabel("Watermark")
      GlassCard(padding = 14.dp) {
        OutlinedTextField(
          value = s.watermark,
          onValueChange = { v -> repo.update { it.copy(watermark = v) } },
          label = { Text("Text on your video (optional)") },
          leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Edit, null, tint = Palette.TextDim) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Palette.Accent,
            unfocusedBorderColor = Palette.Stroke,
            focusedLabelColor = Palette.Accent,
            cursorColor = Palette.Accent,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
        if (caps.supportsImagePick) {
          Spacer(Modifier.height(10.dp))
          WatermarkLogoRow(services, s)
        }
        if (s.watermark.isNotBlank() || s.watermarkImage.isNotBlank()) {
          Spacer(Modifier.height(8.dp))
          SettingValue("Position", s.watermarkPosition.label, AppIcons.Hd, Palette.AccentEnd) { sheet = SettingsSheet.WM_POSITION }
          Text("Size", color = Palette.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
          Segmented(WatermarkSize.entries, s.watermarkSize, { it.label }) { v -> repo.update { it.copy(watermarkSize = v) } }
          Text("Opacity", color = Palette.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
          Segmented(listOf(40, 60, 80, 100), s.watermarkOpacity, { "$it%" }) { v -> repo.update { it.copy(watermarkOpacity = v) } }
        }
      }
    }

    Column {
      SectionLabel("About")
      GlassCard(padding = 14.dp) {
        SettingValue("Platform", caps.platformName, Icons.Filled.Info, Palette.TextDim) {}
        if (caps.appVersion.isNotBlank()) {
          SettingValue("Version", caps.appVersion, Icons.Filled.Info, Palette.TextDim) {}
        }
        Text(
          "Videos are saved to ${services.library.folderDescription}",
          color = Palette.TextDim,
          fontSize = 12.sp,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    }
    Spacer(Modifier.height(12.dp))
  }

  when (sheet) {
    SettingsSheet.RESOLUTION -> PickerSheet("Resolution", onDismiss = { sheet = null }) {
      listOf(480 to "SD", 720 to "HD", 1080 to "Full HD", 1440 to "QHD").forEach { (r, name) ->
        ChoiceRow("${r}p", s.resolution == r, detail = name, icon = AppIcons.Hd) {
          repo.update { it.copy(resolution = r) }
          sheet = null
        }
      }
    }
    SettingsSheet.FPS -> PickerSheet("Frame rate", onDismiss = { sheet = null }) {
      listOf(24, 30, 60).forEach { f ->
        ChoiceRow("$f fps", s.fps == f, icon = AppIcons.Speed, tint = Palette.Violet) {
          repo.update { it.copy(fps = f) }
          sheet = null
        }
      }
    }
    SettingsSheet.BITRATE -> PickerSheet("Bitrate", "Higher bitrate is sharper but makes bigger files", onDismiss = { sheet = null }) {
      listOf(0, 1500, 2500, 4000, 6000, 8000, 12000, 16000).forEach { b ->
        ChoiceRow(
          if (b == 0) "From file size" else "${b / 1000.0} Mbps",
          s.bitrateKbps == b,
          detail = if (b == 0) "${s.copy(bitrateKbps = 0).videoBitrate(caps.supportsHevc) / 1000} kbps for these settings" else null,
          icon = AppIcons.Movie,
          tint = Palette.AccentEnd,
        ) {
          repo.update { it.copy(bitrateKbps = b) }
          sheet = null
        }
      }
    }
    SettingsSheet.SIZE -> PickerSheet("File size", "Smaller files save space but lose a little sharpness", onDismiss = { sheet = null }) {
      FileSizeChoices(services, s)
    }
    SettingsSheet.WM_POSITION -> PickerSheet("Watermark position", onDismiss = { sheet = null }) {
      WatermarkPosition.entries.forEach { p ->
        ChoiceRow(p.label, s.watermarkPosition == p, icon = AppIcons.Hd, tint = Palette.AccentEnd) {
          repo.update { it.copy(watermarkPosition = p) }
          sheet = null
        }
      }
    }
    SettingsSheet.ORIENTATION -> PickerSheet("Orientation", onDismiss = { sheet = null }) {
      VideoOrientation.entries.forEach { o ->
        ChoiceRow(o.label, s.orientation == o, icon = AppIcons.ScreenRotation, tint = Color(0xFF38BDF8)) {
          repo.update { it.copy(orientation = o) }
          sheet = null
        }
      }
    }
    SettingsSheet.COUNTDOWN -> PickerSheet("Countdown", onDismiss = { sheet = null }) {
      listOf(0, 3, 5, 10).forEach { c ->
        ChoiceRow(if (c == 0) "Off" else "$c seconds", s.countdownSec == c, icon = AppIcons.Timer, tint = Palette.Amber) {
          repo.update { it.copy(countdownSec = c) }
          sheet = null
        }
      }
    }
    null -> Unit
  }
}

@Composable
private fun WatermarkLogoRow(services: AppServices, s: RecorderSettings) {
  var preview by remember { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(s.watermarkImage) {
    preview = if (s.watermarkImage.isBlank()) null else services.engine.loadImage(s.watermarkImage)
  }
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Box(
      Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Palette.SurfaceHigh)
        .clickable { services.engine.pickImage(ImageTarget.WATERMARK) },
      contentAlignment = Alignment.Center,
    ) {
      val img = preview
      if (img != null) {
        Image(img, contentDescription = "Logo", contentScale = ContentScale.Fit, modifier = Modifier.size(48.dp))
      } else {
        androidx.compose.material3.Icon(Icons.Filled.Star, null, tint = Palette.TextDim)
      }
    }
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      Text("Logo", color = Palette.Text, fontWeight = FontWeight.Medium)
      Text(
        if (s.watermarkImage.isBlank()) "Add your shop logo from the gallery. PNG with a clear background looks best." else "Shown on every recording and live",
        color = Palette.TextDim,
        fontSize = 12.sp,
      )
    }
    Text(
      if (s.watermarkImage.isBlank()) "Add" else "Remove",
      color = Palette.Accent,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
        if (s.watermarkImage.isBlank()) services.engine.pickImage(ImageTarget.WATERMARK)
        else services.settings.update { it.copy(watermarkImage = "") }
      }.padding(8.dp),
    )
  }
}
