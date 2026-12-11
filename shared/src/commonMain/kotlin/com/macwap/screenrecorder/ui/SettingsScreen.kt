package com.macwap.screenrecorder.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.model.VideoOrientation

@Composable
fun SettingsScreen(services: AppServices, modifier: Modifier = Modifier) {
  val s by services.settings.settings.collectAsState()
  val state by services.engine.state.collectAsState()
  val caps = services.engine.capabilities
  val repo = services.settings

  Column(
    modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    if (state.isActive) {
      Text("Changes apply to the next recording.", style = MaterialTheme.typography.bodySmall)
    }

    Section("Video")
    OptionRow("Resolution", listOf(480, 720, 1080, 1440), s.resolution, { "${it}p" }) { v -> repo.update { it.copy(resolution = v) } }
    OptionRow("Frame rate", listOf(24, 30, 60), s.fps, { "$it fps" }) { v -> repo.update { it.copy(fps = v) } }
    OptionRow(
      "Bitrate", listOf(0, 1500, 2500, 4000, 6000, 8000, 12000, 16000), s.bitrateKbps,
      { if (it == 0) "Auto (${s.videoBitrate() / 1000} kbps)" else "${it / 1000.0} Mbps" },
    ) { v -> repo.update { it.copy(bitrateKbps = v) } }
    if (caps.supportsOrientation) {
      OptionRow("Orientation", VideoOrientation.entries, s.orientation, { it.label }) { v -> repo.update { it.copy(orientation = v) } }
      SwitchRow("Match screen shape (no black bars)", s.fullScreenAspect) { v -> repo.update { it.copy(fullScreenAspect = v) } }
    }

    Section("Audio")
    OptionRow("Audio source", caps.audioModes, s.audioMode, { it.label }) { v -> repo.update { it.copy(audioMode = v) } }

    Section("Controls")
    if (caps.supportsCountdown) {
      OptionRow("Countdown", listOf(0, 3, 5, 10), s.countdownSec, { if (it == 0) "Off" else "$it s" }) { v -> repo.update { it.copy(countdownSec = v) } }
    }
    if (caps.supportsFloatingControls) {
      SwitchRow("Floating control bubble", s.floatingControls) { v -> repo.update { it.copy(floatingControls = v) } }
    }
    if (caps.supportsFacecam) {
      SwitchRow("Facecam (front camera bubble)", s.facecam) { v -> repo.update { it.copy(facecam = v) } }
    }

    Section("Overlay")
    OutlinedTextField(
      value = s.watermark,
      onValueChange = { v -> repo.update { it.copy(watermark = v) } },
      label = { Text("Text watermark (optional)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    if (caps.supportsShowTouches) {
      OutlinedButton(onClick = { services.engine.openShowTouchesSettings() }, modifier = Modifier.padding(top = 8.dp)) {
        Text("Show touches (Developer options)")
      }
    }

    Section("About")
    Text("Platform: ${caps.platformName}", style = MaterialTheme.typography.bodySmall)
    Text("Videos are saved to ${services.library.folderDescription}", style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
private fun Section(title: String) {
  Column(Modifier.padding(top = 16.dp)) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    HorizontalDivider(Modifier.padding(top = 4.dp))
  }
}

@Composable
private fun <T> OptionRow(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    Row(
      Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, modifier = Modifier.weight(1f))
      Text(text(selected), color = MaterialTheme.colorScheme.primary)
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      options.forEach { option ->
        DropdownMenuItem(text = { Text(text(option)) }, onClick = { open = false; onSelect(option) })
      }
    }
  }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = onChange)
  }
}
