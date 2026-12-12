package com.macwap.screenrecorder.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CardShape = RoundedCornerShape(24.dp)

/** Dark card with a hairline border. */
@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  padding: Dp = 18.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier
      .fillMaxWidth()
      .clip(CardShape)
      .background(Brush.verticalGradient(listOf(Palette.SurfaceHigh, Palette.Surface)))
      .border(1.dp, Palette.Stroke, CardShape)
      .padding(padding),
    content = content,
  )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
  Text(
    text.uppercase(),
    color = Palette.TextDim,
    fontSize = 12.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 1.2.sp,
    modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
  )
}

/** Rounded icon in a tinted square. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 40.dp) {
  Box(
    Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.16f)),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.55f))
  }
}

/** Segmented control: one choice out of a few. */
@Composable
fun <T> Segmented(
  options: List<T>,
  selected: T,
  label: (T) -> String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onSelect: (T) -> Unit,
) {
  Row(
    modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(Color(0x14FFFFFF))
      .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    options.forEach { o ->
      val isSel = o == selected
      val bg by animateColorAsState(if (isSel) Color(0x33FFFFFF) else Color.Transparent)
      Box(
        Modifier
          .weight(1f)
          .clip(RoundedCornerShape(12.dp))
          .background(bg)
          .clickable(enabled = enabled) { onSelect(o) }
          .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          label(o),
          color = if (isSel) Color.White else Palette.TextDim,
          fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
          fontSize = 14.sp,
          maxLines = 1,
        )
      }
    }
  }
}

/** Small tile showing a setting and its value; tap to change. */
@Composable
fun QuickTile(
  icon: ImageVector,
  title: String,
  value: String,
  tint: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Column(
    modifier
      .clip(RoundedCornerShape(20.dp))
      .background(Palette.SurfaceHigh)
      .border(1.dp, Palette.Stroke, RoundedCornerShape(20.dp))
      .clickable(onClick = onClick)
      .padding(14.dp),
  ) {
    IconBadge(icon, tint, 34.dp)
    Spacer(Modifier.height(10.dp))
    Text(value, color = Palette.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(title, color = Palette.TextDim, fontSize = 12.sp, maxLines = 1)
  }
}

@Composable
fun SettingSwitch(
  title: String,
  checked: Boolean,
  subtitle: String? = null,
  icon: ImageVector? = null,
  tint: Color = Palette.Accent,
  onChange: (Boolean) -> Unit,
) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onChange(!checked) }.padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      IconBadge(icon, tint, 36.dp)
      Spacer(Modifier.width(12.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(title, color = Palette.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
      if (subtitle != null) Text(subtitle, color = Palette.TextDim, fontSize = 12.sp)
    }
    Switch(
      checked = checked,
      onCheckedChange = onChange,
      colors = SwitchDefaults.colors(checkedTrackColor = Palette.Accent, checkedThumbColor = Color.White),
    )
  }
}

/** A row with a value on the right; tap to open a picker. */
@Composable
fun SettingValue(title: String, value: String, icon: ImageVector? = null, tint: Color = Palette.Accent, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      IconBadge(icon, tint, 36.dp)
      Spacer(Modifier.width(12.dp))
    }
    Text(title, color = Palette.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    Text(value, color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
  }
}

/** Big gradient button. */
@Composable
fun GradientButton(
  text: String,
  modifier: Modifier = Modifier,
  brush: Brush = Palette.AccentBrush,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Row(
    modifier
      .fillMaxWidth()
      .height(58.dp)
      .clip(RoundedCornerShape(18.dp))
      .background(if (enabled) brush else Brush.linearGradient(listOf(Color(0xFF2A2A38), Color(0xFF2A2A38))))
      .clickable(enabled = enabled, onClick = onClick),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
      Spacer(Modifier.width(10.dp))
    }
    Text(text, color = if (enabled) Color.White else Palette.TextDim, fontSize = 17.sp, fontWeight = FontWeight.Bold)
  }
}

/** Round control used while recording. */
@Composable
fun ControlButton(
  icon: ImageVector,
  label: String,
  modifier: Modifier = Modifier,
  active: Boolean = false,
  danger: Boolean = false,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    val bg = when {
      danger -> Palette.AccentBrush
      active -> Brush.linearGradient(listOf(Color(0x55FFFFFF), Color(0x33FFFFFF)))
      else -> Brush.linearGradient(listOf(Color(0x1FFFFFFF), Color(0x14FFFFFF)))
    }
    Box(
      Modifier
        .size(60.dp)
        .clip(CircleShape)
        .background(bg)
        .border(1.dp, Palette.Stroke, CircleShape)
        .clickable(enabled = enabled, onClick = onClick),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = label, tint = if (enabled) Color.White else Palette.TextDim, modifier = Modifier.size(26.dp))
    }
    Spacer(Modifier.height(6.dp))
    Text(label, color = Palette.TextDim, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
  }
}

/** One option in a picker sheet: icon, title, detail and a check when selected. */
@Composable
fun ChoiceRow(
  title: String,
  selected: Boolean,
  detail: String? = null,
  icon: ImageVector? = null,
  tint: Color = Palette.Accent,
  onClick: () -> Unit,
) {
  Row(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(if (selected) tint.copy(alpha = 0.12f) else Color.Transparent)
      .border(1.dp, if (selected) tint.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      IconBadge(icon, if (selected) tint else Palette.TextDim, 38.dp)
      Spacer(Modifier.width(12.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(title, color = Palette.Text, fontSize = 16.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
      if (detail != null) Text(detail, color = Palette.TextDim, fontSize = 12.sp)
    }
    Box(
      Modifier
        .size(24.dp)
        .clip(CircleShape)
        .background(if (selected) tint else Color.Transparent)
        .border(2.dp, if (selected) tint else Palette.TextDim, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
    }
  }
}

/** Bottom sheet with a title, for pickers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerSheet(title: String, subtitle: String? = null, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
  val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = state,
    containerColor = Palette.Surface,
    contentColor = Palette.Text,
  ) {
    Column(
      Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
      if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = Palette.TextDim)
      Spacer(Modifier.height(4.dp))
      content()
    }
  }
}
