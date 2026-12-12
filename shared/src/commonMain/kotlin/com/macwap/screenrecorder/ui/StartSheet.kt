package com.macwap.screenrecorder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.model.FacecamBackground
import com.macwap.screenrecorder.model.FacecamColors
import com.macwap.screenrecorder.model.FileSize
import com.macwap.screenrecorder.model.RecorderSettings
import com.macwap.screenrecorder.model.SessionMode

/**
 * The options sheet shown before a recording or live starts, laid out like One UI's
 * "Start recording with Screen recorder?" dialog: area, audio, taps, then our own extras.
 * Every choice is saved, so the next sheet opens the same way. Android's own screen
 * sharing prompt can only come after this, once Start is pressed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartSheet(services: AppServices, mode: SessionMode) {
  val s by services.settings.settings.collectAsState()
  val state by services.engine.state.collectAsState()
  val caps = services.engine.capabilities
  val repo = services.settings
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val live = mode != SessionMode.RECORD

  ModalBottomSheet(
    onDismissRequest = { services.cancelStart() },
    sheetState = sheetState,
    containerColor = Palette.Surface,
    contentColor = Palette.Text,
  ) {
    // At most about three quarters of the screen. The choices scroll; the buttons stay pinned.
    val screenH = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    Column(Modifier.fillMaxWidth().heightIn(max = screenH * 0.78f)) {
    Column(
      Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp).padding(bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        if (live) "Go live on ${s.livePlatform.label} with Screen Recorder Live?"
        else "Start recording with Screen Recorder Live?",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = Palette.Text,
        lineHeight = 26.sp,
      )
      Text("${s.resolution}p  ·  ${s.fps} fps", fontSize = 13.sp, color = Palette.TextDim)

      SectionLabel("Area to record")
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AudioColumn("Full screen", AppIcons.Fullscreen, selected = true, Modifier.weight(1f)) {}
        Spacer(Modifier.weight(1f))
      }

      SectionLabel("Audio to record")
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        caps.audioModes.forEach { m ->
          AudioColumn(m.shortLabel(), m.icon(), selected = s.audioMode == m, Modifier.weight(1f)) {
            repo.update { it.copy(audioMode = m) }
          }
        }
      }

      if (caps.supportsShowTouches) {
        Row(
          Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.SurfaceHigh)
            .clickable { services.engine.openShowTouchesSettings() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            Text("Show taps and touches", color = Palette.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text("Opens Developer options, where Android keeps this switch", color = Palette.TextDim, fontSize = 12.sp)
          }
          Text("Open", color = Palette.Blue, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
      }

      if (mode != SessionMode.LIVE) {
        SectionLabel("File size")
        FileSizeChoices(services, s)
      }

      if (caps.supportsFacecam) {
        GlassCard(padding = 12.dp) {
          SettingSwitch(
            "Facecam",
            s.facecam,
            subtitle = if (caps.supportsFacecamEffects) "Show your front camera in the video" else "Show your webcam in the video",
            icon = Icons.Filled.Face,
            tint = Palette.Violet,
          ) { v -> repo.update { it.copy(facecam = v) } }
          AnimatedVisibility(visible = s.facecam && caps.supportsFacecamEffects) {
            Column {
              Spacer(Modifier.height(8.dp))
              FacecamBackgroundPicker(services, s)
            }
          }
        }
      }

      if (caps.systemSharePrompt) {
        Text(
          if (state.screenReady) {
            "Screen access is still on from your last recording, so this starts straight away."
          } else {
            "After you tap Start, Android asks once to allow screen sharing. Every app has to show it. " +
              "If it offers a choice, pick \"Share entire screen\". With \"Stay ready after recording\" on, it won't ask again next time."
          },
          color = Palette.TextDim,
          fontSize = 12.sp,
          lineHeight = 16.sp,
        )
      }
    }

    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Stroke))
    Column(
      Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 4.dp, bottom = 10.dp).navigationBarsPadding(),
    ) {
      // One UI style buttons: two text buttons split by a thin line.
      Row(
        Modifier.fillMaxWidth().height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).clickable { services.cancelStart() },
          contentAlignment = Alignment.Center,
        ) {
          Text("Cancel", color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.width(1.dp).height(22.dp).background(Palette.Stroke))
        Box(
          Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).clickable { services.confirmStart() },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            if (live) "Go live" else "Start recording",
            color = Palette.Blue,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
      Text(
        "You can turn this sheet off in Settings.",
        color = Palette.TextDim,
        fontSize = 11.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    }
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(text, color = Palette.TextDim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
}

private fun com.macwap.screenrecorder.model.AudioMode.shortLabel(): String = when (this) {
  com.macwap.screenrecorder.model.AudioMode.NONE -> "None"
  com.macwap.screenrecorder.model.AudioMode.INTERNAL -> "Media"
  com.macwap.screenrecorder.model.AudioMode.MIX -> "Media and mic"
  com.macwap.screenrecorder.model.AudioMode.MIC -> "Mic"
}

@Composable
private fun AudioColumn(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  Column(
    modifier
      .clip(RoundedCornerShape(16.dp))
      .background(if (selected) Palette.Blue.copy(alpha = 0.12f) else Palette.SurfaceHigh)
      .border(1.dp, if (selected) Palette.Blue.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 12.dp, horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(icon, contentDescription = null, tint = if (selected) Palette.Blue else Palette.TextDim, modifier = Modifier.size(26.dp))
    Text(
      label,
      color = if (selected) Palette.Text else Palette.TextDim,
      fontSize = 12.sp,
      textAlign = TextAlign.Center,
      lineHeight = 15.sp,
      modifier = Modifier.height(32.dp),
    )
    Box(
      Modifier.size(20.dp).clip(CircleShape)
        .border(2.dp, if (selected) Palette.Blue else Palette.TextDim, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Palette.Blue))
    }
  }
}

/** Small, Medium and High, each with how many MB a minute of video can take. */
@Composable
fun FileSizeChoices(services: AppServices, s: RecorderSettings) {
  val hevc = services.engine.capabilities.supportsHevc
  val custom = s.bitrateKbps > 0
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FileSize.entries.forEach { f ->
      val selected = !custom && s.fileSize == f
      Column(
        Modifier.weight(1f)
          .clip(RoundedCornerShape(16.dp))
          .background(if (selected) Palette.Blue.copy(alpha = 0.12f) else Palette.SurfaceHigh)
          .border(1.dp, if (selected) Palette.Blue.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(16.dp))
          .clickable { services.settings.update { it.copy(fileSize = f, bitrateKbps = 0) } }
          .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(f.label, color = if (selected) Palette.Text else Palette.TextDim, fontWeight = FontWeight.SemiBold)
        Text(
          "~${s.megabytesPerMinute(f, hevc)} MB/min",
          color = if (selected) Palette.Blue else Palette.TextDim,
          fontSize = 12.sp,
        )
      }
    }
  }
  Text(
    when {
      custom -> "A custom bitrate of ${s.bitrateKbps / 1000.0} Mbps is set in Settings. Pick a size to use the presets again."
      hevc -> "${s.fileSize.detail}. Saved as H.265 for smaller files. Still screens often come out smaller than this."
      else -> "${s.fileSize.detail}. Still screens often come out smaller than this."
    },
    color = Palette.TextDim,
    fontSize = 12.sp,
  )
}

/** Background styles for the facecam, colour swatches and the gallery picture. */
@Composable
fun FacecamBackgroundPicker(services: AppServices, s: RecorderSettings) {
  val repo = services.settings
  val caps = services.engine.capabilities
  var preview by remember { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(s.facecamImage) {
    preview = if (s.facecamImage.isBlank()) null else services.engine.loadImage(s.facecamImage)
  }
  val options = FacecamBackground.entries.filter { it != FacecamBackground.IMAGE || caps.supportsImagePick }

  Text("Background", color = Palette.Text, fontWeight = FontWeight.SemiBold)
  Spacer(Modifier.height(10.dp))
  Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    options.forEach { bg ->
      BackgroundSwatch(bg, s.facecamColor, selected = s.facecamBackground == bg, image = preview) {
        if (bg == FacecamBackground.IMAGE && s.facecamImage.isBlank()) {
          services.engine.pickImage(com.macwap.screenrecorder.model.ImageTarget.FACECAM)
        } else {
          repo.update { it.copy(facecamBackground = bg) }
        }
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
  if (s.facecamBackground == FacecamBackground.IMAGE) {
    Row(
      Modifier.padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable { services.engine.pickImage(com.macwap.screenrecorder.model.ImageTarget.FACECAM) }
        .padding(vertical = 6.dp, horizontal = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(Icons.Filled.Add, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(20.dp))
      Spacer(Modifier.size(6.dp))
      Text(
        if (s.facecamImage.isBlank()) "Choose a picture" else "Choose another picture",
        color = Palette.Accent,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
      )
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
}

@Composable
private fun BackgroundSwatch(
  bg: FacecamBackground,
  color: Long,
  selected: Boolean,
  image: ImageBitmap?,
  onClick: () -> Unit,
) {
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
      FacecamBackground.IMAGE -> Brush.linearGradient(listOf(Color(0xFF2E7D32), Color(0xFF0277BD)))
    }
    Box(
      Modifier.size(58.dp).clip(CircleShape).background(fill)
        .border(if (selected) 3.dp else 1.dp, if (selected) Palette.Accent else Palette.Stroke, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (bg == FacecamBackground.IMAGE && image != null) {
        Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(58.dp).clip(CircleShape))
      }
      Icon(
        if (bg == FacecamBackground.IMAGE && image == null) Icons.Filled.Add else Icons.Filled.Face,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.9f),
        modifier = Modifier.size(30.dp),
      )
    }
    Spacer(Modifier.height(6.dp))
    Text(bg.label, color = if (selected) Palette.Text else Palette.TextDim, fontSize = 12.sp)
  }
}
