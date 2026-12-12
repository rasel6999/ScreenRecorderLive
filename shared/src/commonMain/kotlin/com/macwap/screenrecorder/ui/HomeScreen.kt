package com.macwap.screenrecorder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.model.AudioMode
import com.macwap.screenrecorder.model.FacecamBackground
import com.macwap.screenrecorder.model.FacecamColors
import com.macwap.screenrecorder.model.FacecamShape
import com.macwap.screenrecorder.model.FacecamSize
import com.macwap.screenrecorder.model.LivePlatform
import com.macwap.screenrecorder.model.LiveStatus
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.RecorderState
import com.macwap.screenrecorder.model.SessionMode
import com.macwap.screenrecorder.model.SessionStatus
import com.macwap.screenrecorder.model.VideoOrientation

private enum class HomeMode(val label: String) { RECORD("Record"), LIVE("Go live") }

private enum class Sheet { RESOLUTION, FPS, COUNTDOWN, ORIENTATION, AUDIO }

fun AudioMode.icon(): ImageVector = when (this) {
  AudioMode.NONE -> AppIcons.VolumeOff
  AudioMode.INTERNAL -> AppIcons.VolumeUp
  AudioMode.MIX -> AppIcons.Movie
  AudioMode.MIC -> AppIcons.Mic
}

@Composable
fun HomeScreen(services: AppServices, modifier: Modifier = Modifier) {
  val state by services.engine.state.collectAsState()
  val settings by services.settings.settings.collectAsState()
  val caps = services.engine.capabilities
  var homeMode by remember { mutableStateOf(HomeMode.RECORD) }
  var sheet by remember { mutableStateOf<Sheet?>(null) }

  Column(
    modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Spacer(Modifier.height(6.dp))
    Header(state)

    if (state.isActive) {
      SessionPanel(services, state, settings)
    } else {
      GlassCard {
        Segmented(HomeMode.entries, homeMode, { it.label }) { homeMode = it }
        Spacer(Modifier.height(22.dp))
        val liveReady = settings.liveUrl() != null
        val orbEnabled = homeMode == HomeMode.RECORD || liveReady
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          RecordOrb(
            active = false,
            live = homeMode == HomeMode.LIVE,
            enabled = orbEnabled,
          ) {
            val s = services.settings.current
            when (homeMode) {
              HomeMode.RECORD -> services.engine.start(SessionMode.RECORD, s)
              HomeMode.LIVE -> services.engine.start(
                if (s.recordWhileLive) SessionMode.LIVE_AND_RECORD else SessionMode.LIVE,
                s,
              )
            }
          }
        }
        Spacer(Modifier.height(14.dp))
        Text(
          when {
            homeMode == HomeMode.RECORD -> "Tap to start recording"
            liveReady -> "Tap to go live on ${settings.livePlatform.label}"
            else -> "Add your stream key below to go live"
          },
          color = Palette.Text,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          summary(settings),
          color = Palette.TextDim,
          fontSize = 13.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
      }
    }

    QuickSettings(settings, caps.supportsOrientation, caps.supportsCountdown, enabled = !state.isActive) { sheet = it }

    if (!state.isActive) QuickTileBanner(services)

    AudioCard(services, state, settings)

    if (caps.supportsFacecam) FacecamCard(services, state, settings)

    if (homeMode == HomeMode.LIVE && !state.isActive) LiveCard(services, settings)

    if (caps.notes.isNotBlank()) {
      Text(caps.notes, color = Palette.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
    }
    Spacer(Modifier.height(12.dp))
  }

  when (sheet) {
    Sheet.RESOLUTION -> PickerSheet("Video quality", "Higher quality makes bigger files", onDismiss = { sheet = null }) {
      listOf(480 to "SD", 720 to "HD", 1080 to "Full HD", 1440 to "QHD").forEach { (r, name) ->
        ChoiceRow("${r}p", settings.resolution == r, detail = name, icon = AppIcons.Hd) {
          services.settings.update { it.copy(resolution = r) }
          sheet = null
        }
      }
    }
    Sheet.FPS -> PickerSheet("Frame rate", "60 fps is smoother for games", onDismiss = { sheet = null }) {
      listOf(24 to "Film look", 30 to "Standard", 60 to "Smooth, for games").forEach { (f, name) ->
        ChoiceRow("$f fps", settings.fps == f, detail = name, icon = AppIcons.Speed, tint = Palette.Violet) {
          services.settings.update { it.copy(fps = f) }
          sheet = null
        }
      }
    }
    Sheet.COUNTDOWN -> PickerSheet("Countdown", onDismiss = { sheet = null }) {
      listOf(0, 3, 5, 10).forEach { c ->
        ChoiceRow(if (c == 0) "Off" else "$c seconds", settings.countdownSec == c, icon = AppIcons.Timer, tint = Palette.Amber) {
          services.settings.update { it.copy(countdownSec = c) }
          sheet = null
        }
      }
    }
    Sheet.ORIENTATION -> PickerSheet("Orientation", onDismiss = { sheet = null }) {
      VideoOrientation.entries.forEach { o ->
        ChoiceRow(o.label, settings.orientation == o, icon = AppIcons.ScreenRotation, tint = Palette.Green) {
          services.settings.update { it.copy(orientation = o) }
          sheet = null
        }
      }
    }
    Sheet.AUDIO -> PickerSheet("Sound settings", "Choose what to record", onDismiss = { sheet = null }) {
      AudioChoices(services, state, settings) { sheet = null }
    }
    null -> Unit
  }
}

private fun summary(s: RecorderSettings): String =
  "${s.resolution}p  ·  ${s.fps} fps  ·  ${s.audioMode.label}"

@Composable
private fun Header(state: RecorderState) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text("Screen Recorder", style = GradientTitle)
      Text("Record  ·  Live  ·  Facecam", color = Palette.TextDim, fontSize = 13.sp)
    }
    StatusPill(state)
  }
}

@Composable
private fun StatusPill(state: RecorderState) {
  val (text, color) = when {
    state.liveStatus == LiveStatus.LIVE -> "LIVE" to Palette.YouTube
    state.liveStatus == LiveStatus.RECONNECTING -> "RECONNECTING" to Palette.Amber
    state.liveStatus == LiveStatus.CONNECTING -> "CONNECTING" to Palette.Amber
    state.status == SessionStatus.PAUSED -> "PAUSED" to Palette.Amber
    state.status == SessionStatus.RUNNING -> "REC" to Palette.Accent
    state.status == SessionStatus.COUNTDOWN -> "STARTING" to Palette.Amber
    state.status == SessionStatus.SAVING -> "SAVING" to Palette.Green
    state.isActive -> "WAIT" to Palette.TextDim
    else -> "READY" to Palette.Green
  }
  val blink = rememberInfiniteTransition()
  val a by blink.animateFloat(
    initialValue = 1f,
    targetValue = if (state.status == SessionStatus.RUNNING) 0.25f else 1f,
    animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
  )
  Row(
    Modifier
      .clip(RoundedCornerShape(50))
      .background(color.copy(alpha = 0.14f))
      .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
      .padding(horizontal = 12.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(8.dp).clip(CircleShape).background(color.copy(alpha = a)))
    Spacer(Modifier.width(6.dp))
    Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
  }
}

/** The big round start button with a soft pulsing ring. */
@Composable
private fun RecordOrb(active: Boolean, live: Boolean, enabled: Boolean, onClick: () -> Unit) {
  val t = rememberInfiniteTransition()
  val pulse by t.animateFloat(
    initialValue = 1f,
    targetValue = 1.18f,
    animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
  )
  val brush = when {
    !enabled -> Brush.linearGradient(listOf(Color(0xFF34344A), Color(0xFF26263A)))
    live -> Brush.linearGradient(listOf(Palette.YouTube, Color(0xFFFF5C8A)))
    else -> Palette.AccentBrush
  }
  Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
    if (enabled) {
      Box(
        Modifier.size(150.dp).scale(pulse).clip(CircleShape)
          .background((if (live) Palette.YouTube else Palette.Accent).copy(alpha = 0.18f)),
      )
      Box(
        Modifier.size(150.dp).scale(1f + (pulse - 1f) / 2).clip(CircleShape)
          .background((if (live) Palette.YouTube else Palette.Accent).copy(alpha = 0.22f)),
      )
    }
    Box(
      Modifier.size(132.dp).clip(CircleShape).background(brush)
        .border(3.dp, Color(0x33FFFFFF), CircleShape)
        .clickable(enabled = enabled, onClick = onClick),
      contentAlignment = Alignment.Center,
    ) {
      if (live) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(AppIcons.Live, contentDescription = "Go live", tint = Color.White, modifier = Modifier.size(44.dp))
          Text("LIVE", color = Color.White, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
        }
      } else if (active) {
        Icon(AppIcons.Stop, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(48.dp))
      } else {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color.White))
      }
    }
  }
}

@Composable
private fun SessionPanel(services: AppServices, state: RecorderState, settings: RecorderSettings) {
  val caps = services.engine.capabilities
  val engine = services.engine
  GlassCard {
    if (state.status == SessionStatus.COUNTDOWN) {
      Text("Starting in", color = Palette.TextDim, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
      Text(
        "${state.countdown}",
        style = GradientTitle.copy(fontSize = 88.sp),
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
      )
    } else {
      val label = when (state.status) {
        SessionStatus.STARTING -> "Getting ready…"
        SessionStatus.PAUSED -> "Paused"
        SessionStatus.STOPPING -> "Stopping…"
        SessionStatus.SAVING -> "Saving video…"
        else -> when {
          state.isRecording && state.liveStatus != LiveStatus.OFF -> "Recording and live"
          state.isRecording -> "Recording"
          else -> "Streaming"
        }
      }
      Text(label, color = Palette.TextDim, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
      Text(
        formatElapsed(state.elapsedMs),
        style = GradientTitle.copy(fontSize = 64.sp, letterSpacing = 1.sp),
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
      )
      LiveLine(state)
    }
    Spacer(Modifier.height(18.dp))
    val busy = state.status == SessionStatus.STOPPING || state.status == SessionStatus.SAVING
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
      if (caps.supportsPause && state.isRecording) {
        val paused = state.status == SessionStatus.PAUSED
        ControlButton(
          if (paused) Icons.Filled.PlayArrow else AppIcons.Pause,
          if (paused) "Resume" else "Pause",
          active = paused,
          enabled = state.status == SessionStatus.RUNNING || paused,
        ) { if (paused) engine.resume() else engine.pause() }
      }
      val audio = state.audioMode ?: settings.audioMode
      if (caps.supportsLiveAudioControls && (audio == AudioMode.MIC || audio == AudioMode.MIX)) {
        ControlButton(
          if (state.micMuted) AppIcons.MicOff else AppIcons.Mic,
          if (state.micMuted) "Mic off" else "Mic on",
          active = state.micMuted,
          enabled = !busy,
        ) { engine.toggleMic() }
      }
      if (caps.supportsFacecam) {
        ControlButton(
          AppIcons.Videocam,
          if (state.facecamOn) "Cam on" else "Cam off",
          active = state.facecamOn,
          enabled = !busy,
        ) { engine.toggleFacecam() }
      }
      ControlButton(AppIcons.Stop, "Stop", danger = true, enabled = !busy) { engine.stop() }
    }
  }
}

@Composable
private fun LiveLine(state: RecorderState) {
  if (state.liveStatus == LiveStatus.OFF) return
  val name = state.livePlatform?.label ?: "server"
  val (text, color) = when (state.liveStatus) {
    LiveStatus.CONNECTING -> "Connecting to $name…" to Palette.Amber
    LiveStatus.LIVE -> "You are live on $name" to Palette.YouTube
    LiveStatus.RECONNECTING -> "Connection lost, reconnecting…" to Palette.Amber
    LiveStatus.FAILED -> "Live stream stopped" to Palette.TextDim
    LiveStatus.OFF -> "" to Color.Unspecified
  }
  Text(text, color = color, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
  if (state.liveStatus == LiveStatus.LIVE && state.bitrateKbps > 0) {
    Text(
      "Upload ${state.bitrateKbps} kbps",
      color = Palette.TextDim,
      fontSize = 12.sp,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun QuickSettings(
  s: RecorderSettings,
  orientation: Boolean,
  countdown: Boolean,
  enabled: Boolean,
  onOpen: (Sheet) -> Unit,
) {
  Column {
    SectionLabel("Quick settings")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      QuickTile(AppIcons.Hd, "Quality", "${s.resolution}p", Palette.Accent, Modifier.weight(1f)) {
        if (enabled) onOpen(Sheet.RESOLUTION)
      }
      QuickTile(AppIcons.Speed, "Frame rate", "${s.fps} fps", Palette.Violet, Modifier.weight(1f)) {
        if (enabled) onOpen(Sheet.FPS)
      }
      if (countdown) {
        QuickTile(AppIcons.Timer, "Countdown", if (s.countdownSec == 0) "Off" else "${s.countdownSec}s", Palette.Amber, Modifier.weight(1f)) {
          if (enabled) onOpen(Sheet.COUNTDOWN)
        }
      }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      QuickTile(s.audioMode.icon(), "Sound", s.audioMode.label, Palette.Green, Modifier.weight(2f)) { onOpen(Sheet.AUDIO) }
      if (orientation) {
        QuickTile(AppIcons.ScreenRotation, "Orientation", s.orientation.label, Color(0xFF38BDF8), Modifier.weight(1f)) {
          if (enabled) onOpen(Sheet.ORIENTATION)
        }
      }
    }
  }
}

/** One UI style list of audio sources. During a session it switches the source live. */
@Composable
private fun AudioChoices(services: AppServices, state: RecorderState, settings: RecorderSettings, onPicked: () -> Unit = {}) {
  val caps = services.engine.capabilities
  val current = if (state.isActive) state.audioMode ?: settings.audioMode else settings.audioMode
  val canSwitchLive = caps.supportsLiveAudioControls
  caps.audioModes.forEach { m ->
    ChoiceRow(
      title = m.label,
      selected = current == m,
      detail = m.detail,
      icon = m.icon(),
      tint = Palette.Green,
    ) {
      services.settings.update { it.copy(audioMode = m) }
      if (state.isActive && canSwitchLive) services.engine.setAudioSource(m)
      onPicked()
    }
  }
  if (state.isActive && !canSwitchLive) {
    Text("The new sound setting is used for the next recording.", color = Palette.TextDim, fontSize = 12.sp)
  }
}

@Composable
private fun AudioCard(services: AppServices, state: RecorderState, settings: RecorderSettings) {
  Column {
    SectionLabel("Sound")
    GlassCard(padding = 12.dp) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AudioChoices(services, state, settings)
      }
    }
  }
}

@Composable
private fun FacecamCard(services: AppServices, state: RecorderState, s: RecorderSettings) {
  val repo = services.settings
  Column {
    SectionLabel("Facecam")
    GlassCard {
      SettingSwitch(
        title = "Show my camera",
        subtitle = "Drag it anywhere. Tap it to change size. It shows in the video and the live.",
        checked = if (state.isActive) state.facecamOn else s.facecam,
        icon = Icons.Filled.Face,
        tint = Palette.Violet,
      ) { on ->
        repo.update { it.copy(facecam = on) }
        if (state.isActive && on != state.facecamOn) services.engine.toggleFacecam()
      }
      AnimatedVisibility(visible = s.facecam || state.facecamOn) {
        Column {
          Spacer(Modifier.height(14.dp))
          Text("Background", color = Palette.Text, fontWeight = FontWeight.SemiBold)
          Spacer(Modifier.height(10.dp))
          Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            FacecamBackground.entries.forEach { bg ->
              BackgroundSwatch(bg, s.facecamColor, selected = s.facecamBackground == bg) {
                repo.update { it.copy(facecamBackground = bg) }
              }
            }
          }
          if (s.facecamBackground == FacecamBackground.COLOR) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              FacecamColors.forEach { c ->
                val sel = s.facecamColor == c
                Box(
                  Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                    .border(if (sel) 3.dp else 1.dp, if (sel) Palette.Accent else Palette.Stroke, CircleShape)
                    .clickable { repo.update { it.copy(facecamColor = c) } },
                )
              }
            }
          }
          if (s.facecamBackground != FacecamBackground.NONE) {
            Text(
              "Background effects use the phone's processor and may look less smooth on older phones.",
              color = Palette.TextDim,
              fontSize = 12.sp,
              modifier = Modifier.padding(top = 8.dp),
            )
          }
          Spacer(Modifier.height(16.dp))
          Text("Shape", color = Palette.Text, fontWeight = FontWeight.SemiBold)
          Spacer(Modifier.height(8.dp))
          Segmented(FacecamShape.entries, s.facecamShape, { it.label }) { v -> repo.update { it.copy(facecamShape = v) } }
          Spacer(Modifier.height(14.dp))
          Text("Size", color = Palette.Text, fontWeight = FontWeight.SemiBold)
          Spacer(Modifier.height(8.dp))
          Segmented(FacecamSize.entries, s.facecamSize, { sizeName(it) }) { v -> repo.update { it.copy(facecamSize = v) } }
          Spacer(Modifier.height(8.dp))
          SettingSwitch("Mirror image", s.facecamMirror, icon = AppIcons.Flip, tint = Palette.Violet) { v ->
            repo.update { it.copy(facecamMirror = v) }
          }
          SettingSwitch("White border", s.facecamBorder, icon = Icons.Filled.Face, tint = Palette.Violet) { v ->
            repo.update { it.copy(facecamBorder = v) }
          }
          if (state.isActive) {
            Text(
              "Style changes show the next time the camera opens. Turn it off and on to apply now.",
              color = Palette.TextDim,
              fontSize = 12.sp,
            )
          }
        }
      }
    }
  }
}

private fun sizeName(s: FacecamSize): String = when (s) {
  FacecamSize.SMALL -> "Small"
  FacecamSize.MEDIUM -> "Medium"
  FacecamSize.LARGE -> "Large"
}

@Composable
private fun BackgroundSwatch(bg: FacecamBackground, color: Long, selected: Boolean, onClick: () -> Unit) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
    val fill: Brush = when (bg) {
      FacecamBackground.NONE -> Brush.linearGradient(listOf(Color(0xFF3A3A4A), Color(0xFF22222E)))
      FacecamBackground.REMOVE -> Brush.linearGradient(
        0f to Color(0xFF9CA3AF), 0.25f to Color(0xFF9CA3AF), 0.25f to Color(0xFFE5E7EB),
        0.5f to Color(0xFFE5E7EB), 0.5f to Color(0xFF9CA3AF), 0.75f to Color(0xFF9CA3AF),
        0.75f to Color(0xFFE5E7EB), 1f to Color(0xFFE5E7EB),
      )
      FacecamBackground.BLUR -> Brush.radialGradient(listOf(Color(0xFFB6C2D9), Color(0xFF55607A)))
      FacecamBackground.COLOR -> Brush.linearGradient(listOf(Color(color), Color(color)))
      FacecamBackground.GRADIENT -> Brush.linearGradient(listOf(Color(0xFFFF5F6D), Color(0xFF8E2DE2), Color(0xFF4A00E0)))
    }
    Box(
      Modifier.size(58.dp).clip(CircleShape).background(fill)
        .border(if (selected) 3.dp else 1.dp, if (selected) Palette.Accent else Palette.Stroke, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Filled.Face, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(30.dp))
    }
    Spacer(Modifier.height(6.dp))
    Text(bg.label, color = if (selected) Palette.Text else Palette.TextDim, fontSize = 12.sp)
  }
}

@Composable
private fun LiveCard(services: AppServices, settings: RecorderSettings) {
  var showKey by remember { mutableStateOf(false) }
  var showServer by remember { mutableStateOf(false) }
  val platform = settings.livePlatform
  val brand = brandColor(platform)
  Column {
    SectionLabel("Live stream")
    GlassCard {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LivePlatform.entries.forEach { p ->
          val sel = p == platform
          val c = brandColor(p)
          Column(
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(18.dp))
              .background(if (sel) c.copy(alpha = 0.2f) else Color(0x0FFFFFFF))
              .border(if (sel) 2.dp else 1.dp, if (sel) c else Palette.Stroke, RoundedCornerShape(18.dp))
              .clickable { services.settings.update { it.copy(livePlatform = p) } }
              .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
              when (p) {
                LivePlatform.YOUTUBE -> Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                LivePlatform.FACEBOOK -> Text("f", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                LivePlatform.CUSTOM -> Icon(AppIcons.Live, null, tint = Color.White, modifier = Modifier.size(20.dp))
              }
            }
            Spacer(Modifier.height(8.dp))
            Text(if (p == LivePlatform.CUSTOM) "Custom" else p.label, color = Palette.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
      Spacer(Modifier.height(16.dp))
      val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = brand,
        unfocusedBorderColor = Palette.Stroke,
        focusedLabelColor = brand,
        cursorColor = brand,
      )
      if (platform == LivePlatform.CUSTOM || showServer) {
        OutlinedTextField(
          value = settings.serverFor(platform),
          onValueChange = { v -> services.settings.update { it.withServer(platform, v.trim()) } },
          label = { Text("Server URL") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors = fieldColors,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
      }
      OutlinedTextField(
        value = settings.keyFor(platform),
        onValueChange = { v -> services.settings.update { it.withKey(platform, v.trim()) } },
        label = { Text("Stream key") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors,
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
          Icon(
            if (showKey) AppIcons.VisibilityOff else AppIcons.Visibility,
            contentDescription = if (showKey) "Hide key" else "Show key",
            tint = Palette.TextDim,
            modifier = Modifier.clip(CircleShape).clickable { showKey = !showKey }.padding(8.dp),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      Text(platform.keyHelp, color = Palette.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
      if (platform != LivePlatform.CUSTOM) {
        Text(
          if (showServer) "Hide server address" else "Change server address",
          color = brand,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(top = 8.dp).clickable { showServer = !showServer },
        )
      }
      Spacer(Modifier.height(6.dp))
      SettingSwitch(
        "Also save a recording",
        settings.recordWhileLive,
        subtitle = "Keep a copy of the live on this device",
        icon = AppIcons.Movie,
        tint = brand,
      ) { c -> services.settings.update { it.copy(recordWhileLive = c) } }
      Spacer(Modifier.height(10.dp))
      GradientButton(
        "Go live on ${platform.label}",
        brush = Brush.linearGradient(listOf(brand, brand.copy(alpha = 0.75f))),
        icon = AppIcons.Live,
        enabled = settings.liveUrl() != null,
      ) {
        val s = services.settings.current
        services.engine.start(if (s.recordWhileLive) SessionMode.LIVE_AND_RECORD else SessionMode.LIVE, s)
      }
    }
  }
}

private fun brandColor(p: LivePlatform): Color = when (p) {
  LivePlatform.YOUTUBE -> Palette.YouTube
  LivePlatform.FACEBOOK -> Palette.Facebook
  LivePlatform.CUSTOM -> Palette.Violet
}
