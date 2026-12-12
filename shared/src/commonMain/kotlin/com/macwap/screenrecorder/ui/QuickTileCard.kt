package com.macwap.screenrecorder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.model.QuickTileSupport

/** Asks to add the "Record screen" button to the quick panel. Hidden once it is there. */
@Composable
fun QuickTileBanner(services: AppServices) {
  val engine = services.engine
  if (engine.quickTileSupport == QuickTileSupport.NONE) return
  val added by engine.quickTileAdded.collectAsState()
  if (added) return
  var steps by remember { mutableStateOf(false) }
  GlassCard(padding = 14.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconBadge(AppIcons.TouchApp, Palette.Green, 42.dp)
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text("Record from the quick panel", color = Palette.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text("Add a Record screen button next to Wi-Fi and Bluetooth", color = Palette.TextDim, fontSize = 12.sp)
      }
      Spacer(Modifier.width(8.dp))
      Text(
        "Add",
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Palette.AccentBrush)
          .clickable { addTile(services) { steps = true } }
          .padding(horizontal = 18.dp, vertical = 9.dp),
      )
    }
  }
  if (steps) QuickTileSteps { steps = false }
}

/** Settings row for the same button. */
@Composable
fun QuickTileSettingRow(services: AppServices) {
  val engine = services.engine
  if (engine.quickTileSupport == QuickTileSupport.NONE) return
  val added by engine.quickTileAdded.collectAsState()
  var steps by remember { mutableStateOf(false) }
  SettingValue("Quick panel button", if (added) "Added" else "Add", AppIcons.TouchApp, Palette.Green) {
    if (added) steps = true else addTile(services) { steps = true }
  }
  if (steps) QuickTileSteps(alreadyAdded = added) { steps = false }
}

private fun addTile(services: AppServices, showSteps: () -> Unit) {
  when (services.engine.quickTileSupport) {
    QuickTileSupport.PROMPT -> services.engine.requestAddQuickTile()
    QuickTileSupport.MANUAL -> showSteps()
    QuickTileSupport.NONE -> Unit
  }
}

@Composable
private fun QuickTileSteps(alreadyAdded: Boolean = false, onDismiss: () -> Unit) {
  PickerSheet(
    if (alreadyAdded) "Record screen is in your quick panel" else "Add the Record screen button",
    if (alreadyAdded) "To move or remove it, use the same edit screen" else "It takes a few seconds",
    onDismiss = onDismiss,
  ) {
    listOf(
      "Swipe down from the top of the screen twice to open the full quick panel.",
      "Tap the pencil (Edit) button.",
      "Find Record screen with the red record icon in the available buttons.",
      "Hold it and drag it up into your buttons, then tap Done.",
    ).forEachIndexed { i, text ->
      Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(Palette.Accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
          Text("${i + 1}", color = Palette.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, color = Palette.Text, fontSize = 14.sp)
      }
    }
    Spacer(Modifier.size(8.dp))
    GradientButton("Got it") { onDismiss() }
  }
}
