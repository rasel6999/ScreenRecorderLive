package com.macwap.screenrecorder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.model.LivePlatform
import com.macwap.screenrecorder.model.LiveStatus
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.model.SessionStatus

@Composable
fun HomeScreen(services: AppServices, modifier: Modifier = Modifier) {
  val state by services.engine.state.collectAsState()
  val settings by services.settings.settings.collectAsState()
  val caps = services.engine.capabilities

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text("Screen Recorder Live", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

    StatusCard(state)

    if (state.isActive) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        if (caps.supportsPause && state.isRecording && state.mode == SessionMode.RECORD) {
          if (state.status == SessionStatus.PAUSED) {
            OutlinedButton(onClick = { services.engine.resume() }, modifier = Modifier.weight(1f)) { Text("Resume") }
          } else {
            OutlinedButton(
              onClick = { services.engine.pause() },
              enabled = state.status == SessionStatus.RUNNING,
              modifier = Modifier.weight(1f),
            ) { Text("Pause") }
          }
        }
        Button(
          onClick = { services.engine.stop() },
          enabled = state.status != SessionStatus.STOPPING && state.status != SessionStatus.SAVING,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.weight(1f),
        ) { Text("Stop") }
      }
    } else {
      IdleControls(services)
    }
  }
}

@Composable
private fun IdleControls(services: AppServices) {
  val settings by services.settings.settings.collectAsState()
  val caps = services.engine.capabilities
  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Button(
      onClick = { services.engine.start(SessionMode.RECORD, services.settings.current) },
      modifier = Modifier.fillMaxWidth().height(64.dp),
    ) { Text("Start recording", fontSize = 18.sp) }

    Text(
      "${settings.resolution}p  •  ${settings.fps} fps  •  ${settings.videoBitrate() / 1000} kbps  •  ${settings.audioMode.label}",
      style = MaterialTheme.typography.bodySmall,
    )

    LiveCard(services)

    if (caps.notes.isNotBlank()) {
      Text(caps.notes, style = MaterialTheme.typography.bodySmall)
    }
  }
}

@Composable
private fun StatusCard(state: RecorderState) {
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      val label = when (state.status) {
        SessionStatus.IDLE -> "Ready"
        SessionStatus.STARTING -> "Starting…"
        SessionStatus.COUNTDOWN -> "Starting in ${state.countdown}"
        SessionStatus.RUNNING -> if (state.isRecording) "Recording" else "Running"
        SessionStatus.PAUSED -> "Paused"
        SessionStatus.STOPPING -> "Stopping…"
        SessionStatus.SAVING -> "Saving video…"
      }
      Text(label, style = MaterialTheme.typography.titleMedium)
      Text(
        formatElapsed(state.elapsedMs),
        fontSize = 44.sp,
        fontWeight = FontWeight.Bold,
        color = if (state.status == SessionStatus.RUNNING) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      )
      if (state.liveStatus != LiveStatus.OFF) {
        val (text, color) = when (state.liveStatus) {
          LiveStatus.CONNECTING -> "Connecting to ${state.livePlatform?.label ?: "server"}…" to Color(0xFFFFA000)
          LiveStatus.LIVE -> "LIVE on ${state.livePlatform?.label ?: "server"}" to Color(0xFFE53935)
          LiveStatus.RECONNECTING -> "Connection lost, reconnecting…" to Color(0xFFFFA000)
          LiveStatus.FAILED -> "Live stream stopped" to Color(0xFF757575)
          LiveStatus.OFF -> "" to Color.Unspecified
        }
        Text(text, color = color, fontWeight = FontWeight.Bold)
        if (state.liveStatus == LiveStatus.LIVE && state.bitrateKbps > 0) {
          Text("Upload: ${state.bitrateKbps} kbps", style = MaterialTheme.typography.bodySmall)
        }
      }
    }
  }
}

@Composable
private fun LiveCard(services: AppServices) {
  val settings by services.settings.settings.collectAsState()
  var showKey by remember { mutableStateOf(false) }
  val platform = settings.livePlatform

  Card(modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Go live", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LivePlatform.entries.forEach { p ->
          FilterChip(
            selected = platform == p,
            onClick = { services.settings.update { it.copy(livePlatform = p) } },
            label = { Text(p.label) },
          )
        }
      }
      OutlinedTextField(
        value = settings.serverFor(platform),
        onValueChange = { v -> services.settings.update { it.withServer(platform, v.trim()) } },
        label = { Text("Server URL") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = settings.keyFor(platform),
        onValueChange = { v -> services.settings.update { it.withKey(platform, v.trim()) } },
        label = { Text("Stream key") },
        singleLine = true,
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
          TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show") }
        },
        modifier = Modifier.fillMaxWidth(),
      )
      Text(platform.keyHelp, style = MaterialTheme.typography.bodySmall)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
          checked = settings.recordWhileLive,
          onCheckedChange = { c -> services.settings.update { it.copy(recordWhileLive = c) } },
        )
        Text("Also save a recording on this device")
      }
      Spacer(Modifier.height(4.dp))
      Button(
        onClick = {
          val s = services.settings.current
          services.engine.start(if (s.recordWhileLive) SessionMode.LIVE_AND_RECORD else SessionMode.LIVE, s)
        },
        enabled = settings.liveUrl() != null,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F), contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(56.dp),
      ) { Text("Go live on ${platform.label}", fontSize = 17.sp) }
    }
  }
}
