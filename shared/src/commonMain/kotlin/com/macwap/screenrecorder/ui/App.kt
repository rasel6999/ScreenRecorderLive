package com.macwap.screenrecorder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.macwap.screenrecorder.data.AppServices

private val Red = Color(0xFFE53935)

private enum class Tab(val label: String) { HOME("Record"), VIDEOS("Videos"), SETTINGS("Settings") }

@Composable
fun App(services: AppServices) {
  val dark = isSystemInDarkTheme()
  val colors = if (dark) {
    darkColorScheme(primary = Color(0xFFFF6E66), secondary = Color(0xFF80CBC4))
  } else {
    lightColorScheme(primary = Red, secondary = Color(0xFF00897B))
  }
  MaterialTheme(colorScheme = colors) {
    var tab by remember { mutableStateOf(Tab.HOME) }
    val snackbar = remember { SnackbarHostState() }
    val state by services.engine.state.collectAsState()

    LaunchedEffect(state.message) {
      val msg = state.message ?: return@LaunchedEffect
      services.engine.clearMessage()
      snackbar.showSnackbar(msg)
    }

    Scaffold(
      snackbarHost = { SnackbarHost(snackbar) },
      bottomBar = {
        NavigationBar {
          Tab.entries.forEach { t ->
            NavigationBarItem(
              selected = tab == t,
              onClick = { tab = t },
              icon = {
                Icon(
                  when (t) {
                    Tab.HOME -> Icons.Filled.Home
                    Tab.VIDEOS -> Icons.Filled.PlayArrow
                    Tab.SETTINGS -> Icons.Filled.Settings
                  },
                  contentDescription = t.label,
                )
              },
              label = { Text(t.label) },
            )
          }
        }
      },
    ) { padding ->
      val modifier = Modifier.padding(padding)
      when (tab) {
        Tab.HOME -> HomeScreen(services, modifier)
        Tab.VIDEOS -> VideosScreen(services, modifier)
        Tab.SETTINGS -> SettingsScreen(services, modifier)
      }
    }
  }
}
