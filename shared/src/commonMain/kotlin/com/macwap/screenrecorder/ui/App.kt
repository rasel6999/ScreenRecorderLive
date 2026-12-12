package com.macwap.screenrecorder.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macwap.screenrecorder.data.AppServices

private enum class Tab(val label: String) { HOME("Record"), VIDEOS("Videos"), SETTINGS("Settings") }

@Composable
fun App(services: AppServices) {
  val settings by services.settings.settings.collectAsState()
  AppTheme(settings.themeMode) {
    var tab by remember { mutableStateOf(Tab.HOME) }
    val snackbar = remember { SnackbarHostState() }
    val state by services.engine.state.collectAsState()

    // Screen access kept from before "Stay ready" was turned off: let it go.
    LaunchedEffect(settings.keepScreenReady, state.screenReady, state.isActive) {
      if (!settings.keepScreenReady && state.screenReady && !state.isActive) services.engine.releaseScreen()
    }

    // Facecam is chosen per recording: switch it off once a recording ends.
    var wasActive by remember { mutableStateOf(false) }
    LaunchedEffect(state.isActive) {
      if (wasActive && !state.isActive && settings.facecam) services.settings.update { it.copy(facecam = false) }
      wasActive = state.isActive
    }

    LaunchedEffect(state.message) {
      val msg = state.message ?: return@LaunchedEffect
      services.engine.clearMessage()
      snackbar.showSnackbar(msg)
    }

    Box(Modifier.fillMaxSize().background(Palette.Background)) {
      Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
          SnackbarHost(snackbar) { data ->
            Snackbar(
              data,
              shape = RoundedCornerShape(16.dp),
              containerColor = Palette.SurfaceHigh,
              contentColor = Palette.Text,
            )
          }
        },
        bottomBar = { BottomBar(tab) { tab = it } },
      ) { padding ->
        val modifier = Modifier.padding(padding).statusBarsPadding()
        AnimatedContent(
          targetState = tab,
          transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { t ->
          when (t) {
            Tab.HOME -> HomeScreen(services, modifier)
            Tab.VIDEOS -> VideosScreen(services, modifier)
            Tab.SETTINGS -> SettingsScreen(services, modifier)
          }
        }
      }
    }

    val prompt by services.startPrompt.collectAsState()
    prompt?.let { StartSheet(services, it) }
  }
}

@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
  Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
    Row(
      Modifier
        .fillMaxWidth()
        .height(66.dp)
        .clip(RoundedCornerShape(24.dp))
        .background(Palette.NavBar)
        .padding(6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Tab.entries.forEach { t ->
        val isSel = t == selected
        val bg by animateColorAsState(if (isSel) Palette.SurfaceHigh else Color.Transparent)
        val fg by animateColorAsState(if (isSel) Palette.Text else Palette.TextDim)
        Column(
          Modifier
            .weight(1f)
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable { onSelect(t) },
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(tabIcon(t), contentDescription = t.label, tint = fg, modifier = Modifier.size(22.dp))
          Spacer(Modifier.height(2.dp))
          Text(t.label, color = fg, fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
        }
      }
    }
  }
}

private fun tabIcon(t: Tab): ImageVector = when (t) {
  Tab.HOME -> AppIcons.Videocam
  Tab.VIDEOS -> AppIcons.Movie
  Tab.SETTINGS -> Icons.Filled.Settings
}
