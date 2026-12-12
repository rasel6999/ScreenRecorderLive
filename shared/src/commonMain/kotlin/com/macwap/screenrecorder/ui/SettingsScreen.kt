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
import com.macwap.screenrecorder.model.VideoOrientation

private enum class SettingsSheet { RESOLUTION, FPS, BITRATE, ORIENTATION, COUNTDOWN, SIZE }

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
            subtitle = "Pause, mic, sound, camera and stop over any app",
            icon = Icons.Filled.Star,
            tint = Palette.Accent,
          ) { v -> repo.update { it.copy(floatingControls = v) } }
        }
        if (caps.supportsFacecam) {
          SettingSwitch(
            "Facecam at start",
            s.facecam,
            subtitle = "Open the front camera when recording starts",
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
      }
    }

    Column {
      SectionLabel("About")
      GlassCard(padding = 14.dp) {
        SettingValue("Platform", caps.platformName, Icons.Filled.Info, Palette.TextDim) {}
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
