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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
 * The options sheet shown before a recording or live starts, in the spirit of One UI's
 * "Start recording?" sheet. Every choice is saved, so the next sheet opens the same way.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartSheet(services: AppServices, mode: SessionMode) {
  val s by services.settings.settings.collectAsState()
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
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        if (live) "Go live on ${s.livePlatform.label}?" else "Start recording?",
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = Palette.Text,
      )
      Text("${s.resolution}p  ·  ${s.fps} fps", fontSize = 13.sp, color = Palette.TextDim)

      Spacer(Modifier.height(2.dp))
      Text("Sound", color = Palette.Text, fontWeight = FontWeight.SemiBold)
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        caps.audioModes.forEach { m ->
          AudioColumn(m.label, m.icon(), selected = s.audioMode == m, Modifier.weight(1f)) {
            repo.update { it.copy(audioMode = m) }
          }
        }
      }

      if (mode != SessionMode.LIVE) {
        Spacer(Modifier.height(2.dp))
        Text("File size", color = Palette.Text, fontWeight = FontWeight.SemiBold)
        FileSizeChoices(services, s)
      }

      if (caps.supportsFacecam) {
        GlassCard(padding = 12.dp) {
          SettingSwitch(
            "Facecam",
            s.facecam,
            subtitle = "Show your front camera in the video",
            icon = Icons.Filled.Face,
            tint = Palette.Violet,
          ) { v -> repo.update { it.copy(facecam = v) } }
          AnimatedVisibility(visible = s.facecam) {
            Column {
              Spacer(Modifier.height(8.dp))
              FacecamBackgroundPicker(services, s)
            }
          }
        }
      }

      if (caps.supportsShowTouches) {
        GlassCard(padding = 12.dp) {
          SettingValue("Show taps", "Open settings", AppIcons.TouchApp, Palette.Green) {
            services.engine.openShowTouchesSettings()
          }
          Text(
            "Android lets only its own settings turn this on. This opens Developer options, where you can switch on \"Show taps\".",
            color = Palette.TextDim,
            fontSize = 12.sp,
          )
        }
      }

      Spacer(Modifier.height(4.dp))
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
          Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(18.dp))
            .border(1.dp, Palette.Stroke, RoundedCornerShape(18.dp))
            .clickable { services.cancelStart() },
          contentAlignment = Alignment.Center,
        ) {
          Text("Cancel", color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        GradientButton(
          if (live) "Go live" else "Start",
          modifier = Modifier.weight(1.6f),
          icon = if (live) AppIcons.Live else AppIcons.Videocam,
        ) { services.confirmStart() }
      }
      Text(
        "You can turn this sheet off in Settings.",
        color = Palette.TextDim,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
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
      .background(if (selected) Palette.Green.copy(alpha = 0.12f) else Palette.SurfaceHigh)
      .border(1.dp, if (selected) Palette.Green.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 12.dp, horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(icon, contentDescription = null, tint = if (selected) Palette.Green else Palette.TextDim, modifier = Modifier.size(26.dp))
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
        .border(2.dp, if (selected) Palette.Green else Palette.TextDim, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Palette.Green))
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
          .background(if (selected) Palette.Accent.copy(alpha = 0.12f) else Palette.SurfaceHigh)
          .border(1.dp, if (selected) Palette.Accent.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(16.dp))
          .clickable { services.settings.update { it.copy(fileSize = f, bitrateKbps = 0) } }
          .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(f.label, color = if (selected) Palette.Text else Palette.TextDim, fontWeight = FontWeight.SemiBold)
        Text(
          "~${s.megabytesPerMinute(f, hevc)} MB/min",
          color = if (selected) Palette.Accent else Palette.TextDim,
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
