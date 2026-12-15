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

private enum class Sheet { RESOLUTION, FPS, COUNTDOWN, ORIENTATION, AUDIO, SIZE }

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
    Header(state, if (caps.supportsScreenshot) ({ services.engine.takeScreenshot() }) else null)

    if (state.screenReady && !state.isActive) {
      GlassCard(padding = 12.dp) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
          IconBadge(AppIcons.Visibility, Palette.Green, 34.dp)
          Spacer(Modifier.width(10.dp))
          Text(
            "Ready: the next recording starts without asking",
            color = Palette.Text,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
          )
          Text(
            "Release",
            color = Palette.Accent,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { services.engine.releaseScreen() }.padding(8.dp),
          )
        }
      }
    }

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
              HomeMode.RECORD -> services.requestStart(SessionMode.RECORD)
              HomeMode.LIVE -> services.requestStart(
                if (s.recordWhileLive) SessionMode.LIVE_AND_RECORD else SessionMode.LIVE,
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

    if (caps.supportsScreenshot) ScreenshotCard(services)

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
    Sheet.SIZE -> PickerSheet("File size", "Smaller files save space but lose a little sharpness", onDismiss = { sheet = null }) {
      FileSizeChoices(services, settings)
    }
    null -> Unit
  }
}

@Composable
private fun ScreenshotCard(services: AppServices) {
  val hints = services.engine.shortcutHints
  GlassCard(padding = 14.dp) {
    Row(
      Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { services.engine.takeScreenshot() }.padding(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconBadge(AppIcons.Screenshot, Palette.Violet, 40.dp)
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text("Take a screenshot", color = Palette.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text("Select an area, then add arrows, boxes, text or blur", color = Palette.TextDim, fontSize = 12.sp)
      }
    }
    if (hints.isNotEmpty()) {
      Spacer(Modifier.height(10.dp))
      Text("Shortcuts that work in any app", color = Palette.TextDim, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
      hints.forEach { (action, keys) ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(action, color = Palette.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
          Text(
            keys,
            color = Palette.Text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.SurfaceHigh).padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}

private fun summary(s: RecorderSettings): String =
  "${s.resolution}p  ·  ${s.fps} fps  ·  ${s.audioMode.label}"

/** One UI style title: the app name on the left with a calm gap above it. */
@Composable
private fun Header(state: RecorderState, onScreenshot: (() -> Unit)? = null) {
  Row(
    Modifier.fillMaxWidth().padding(start = 6.dp, top = 28.dp, bottom = 4.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    Column(Modifier.weight(1f)) {
      Text("Screen recorder", color = Palette.Text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp)
      Text(
        when {
          state.isActive -> "Recording in progress"
          state.screenReady -> "Ready to record"
          else -> "Record, go live, add your face"
        },
        color = Palette.TextDim,
        fontSize = 14.sp,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
    if (state.isActive) StatusPill(state)
    if (onScreenshot != null) {
      Spacer(Modifier.width(10.dp))
      Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Palette.Violet.copy(alpha = 0.16f))
          .clickable(onClick = onScreenshot),
        contentAlignment = Alignment.Center,
      ) {
        Icon(AppIcons.Screenshot, contentDescription = "Take a screenshot", tint = Palette.Violet, modifier = Modifier.size(24.dp))
      }
    }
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
    !enabled -> Brush.linearGradient(listOf(Palette.SurfaceHigh, Palette.SurfaceHigh))
    live -> Brush.linearGradient(listOf(Palette.YouTube, Palette.YouTube))
    else -> Brush.linearGradient(listOf(Palette.Accent, Palette.Accent))
  }
  Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
    if (enabled) {
      Box(
        Modifier.size(150.dp).scale(pulse).clip(CircleShape)
          .background((if (live) Palette.YouTube else Palette.Accent).copy(alpha = 0.10f)),
      )
      Box(
        Modifier.size(150.dp).scale(1f + (pulse - 1f) / 2).clip(CircleShape)
          .background((if (live) Palette.YouTube else Palette.Accent).copy(alpha = 0.14f)),
      )
    }
    Box(
      Modifier.size(132.dp).clip(CircleShape).background(brush)
        .border(6.dp, Color(0x26FFFFFF), CircleShape)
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
    SectionLabel("Video")
    GlassCard(padding = 0.dp) {
      OneUiRow(AppIcons.Hd, Color(0xFF3E91FF), "Video quality", "${s.resolution}p", enabled) { onOpen(Sheet.RESOLUTION) }
      RowDivider()
      OneUiRow(AppIcons.Speed, Palette.Violet, "Frame rate", "${s.fps} fps", enabled) { onOpen(Sheet.FPS) }
      RowDivider()
      OneUiRow(
        AppIcons.Folder,
        Color(0xFFFF8A3D),
        "File size",
        if (s.bitrateKbps > 0) "Custom" else s.fileSize.label,
        enabled,
      ) { onOpen(Sheet.SIZE) }
      if (orientation) {
        RowDivider()
        OneUiRow(AppIcons.ScreenRotation, Color(0xFF26B4C8), "Orientation", s.orientation.label, enabled) { onOpen(Sheet.ORIENTATION) }
      }
      if (countdown) {
        RowDivider()
        OneUiRow(
          AppIcons.Timer,
          Palette.Amber,
          "Countdown",
          if (s.countdownSec == 0) "Off" else "${s.countdownSec} seconds",
          enabled,
        ) { onOpen(Sheet.COUNTDOWN) }
      }
    }
  }
}

/** A One UI settings row: round coloured icon, title, and the current value in blue under it. */
@Composable
private fun OneUiRow(
  icon: ImageVector,
  tint: Color,
  title: String,
  value: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
      Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
    Spacer(Modifier.width(16.dp))
    Column(Modifier.weight(1f)) {
      Text(title, color = if (enabled) Palette.Text else Palette.TextDim, fontSize = 17.sp)
      Text(value, color = if (enabled) Palette.Blue else Palette.TextDim, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
    }
  }
}

@Composable
private fun RowDivider() {
  Box(Modifier.padding(start = 70.dp, end = 18.dp).fillMaxWidth().height(1.dp).background(Palette.Stroke))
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
        subtitle = if (services.engine.capabilities.supportsFacecamEffects) {
          "Drag it anywhere. Tap it to change size. It shows in the video and the live."
        } else {
          "Your webcam in a corner of the video and the live, across from the watermark."
        },
        checked = if (state.isActive) state.facecamOn else s.facecam,
        icon = Icons.Filled.Face,
        tint = Palette.Violet,
      ) { on ->
        repo.update { it.copy(facecam = on) }
        if (state.isActive && on != state.facecamOn) services.engine.toggleFacecam()
      }
      AnimatedVisibility(visible = s.facecam || state.facecamOn) {
        Column {
          if (services.engine.capabilities.supportsFacecamEffects) {
            Spacer(Modifier.height(14.dp))
            FacecamBackgroundPicker(services, s)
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
              .background(if (sel) c.copy(alpha = 0.2f) else Palette.Wash)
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
      val caps = services.engine.capabilities
      if (caps.supportsMultiStream) {
        Spacer(Modifier.height(10.dp))
        Text("Go live on more at once", color = Palette.Text, fontWeight = FontWeight.SemiBold)
        LivePlatform.entries.filter { it != platform }.forEach { other ->
          val ready = settings.liveUrl(other) != null
          SettingSwitch(
            "Also live on ${other.label}",
            ready && other in settings.extraPlatforms,
            subtitle = if (ready) "Same video to both. It needs about twice the upload speed." else "Tap ${if (other == LivePlatform.CUSTOM) "Custom" else other.label} above and add its stream key first",
            icon = AppIcons.Live,
            tint = brandColor(other),
          ) { on ->
            if (!ready) {
              services.settings.update { it.copy(livePlatform = other) }
            } else {
              services.settings.update {
                it.copy(extraPlatforms = if (on) it.extraPlatforms + other else it.extraPlatforms - other)
              }
            }
          }
        }
      }
      if (caps.supportsChatOverlay) {
        Spacer(Modifier.height(10.dp))
        SettingSwitch(
          "Show YouTube chat on screen",
          settings.chatOverlay,
          subtitle = "A small chat window that viewers see in the live too",
          icon = AppIcons.Visibility,
          tint = Palette.YouTube,
        ) { v -> services.settings.update { it.copy(chatOverlay = v) } }
        if (settings.chatOverlay) {
          OutlinedTextField(
            value = settings.youtubeChatLink,
            onValueChange = { v -> services.settings.update { it.copy(youtubeChatLink = v.trim()) } },
            label = { Text("YouTube live link or video ID") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            if (settings.youtubeChatVideoId() != null) "Chat opens when you go live. You can also open it from the bubble."
            else "Copy the link of your live from YouTube Studio (Share button) and paste it here.",
            color = Palette.TextDim,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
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
        services.requestStart(if (s.recordWhileLive) SessionMode.LIVE_AND_RECORD else SessionMode.LIVE)
      }
    }
  }
}

private fun brandColor(p: LivePlatform): Color = when (p) {
  LivePlatform.YOUTUBE -> Palette.YouTube
  LivePlatform.FACEBOOK -> Palette.Facebook
  LivePlatform.CUSTOM -> Palette.Violet
}
