package com.macwap.screenrecorder.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.macwap.screenrecorder.data.AppServices
import com.macwap.screenrecorder.data.VideoLibrary
import com.macwap.screenrecorder.model.VideoItem
import kotlinx.coroutines.launch

@Composable
fun VideosScreen(services: AppServices, modifier: Modifier = Modifier) {
  val library = services.library
  val state by services.engine.state.collectAsState()
  var refresh by remember { mutableIntStateOf(0) }
  var items by remember { mutableStateOf<List<VideoItem>?>(null) }
  var toDelete by remember { mutableStateOf<VideoItem?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(refresh, state.savedCount) {
    items = runCatching { library.list() }.getOrDefault(emptyList())
  }

  Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      Text("My videos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
      TextButton(onClick = { library.openFolder() }) { Text("Folder") }
      IconButton(onClick = { refresh++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
    }
    val list = items
    when {
      list == null -> Text("Loading…")
      list.isEmpty() -> Text("No recordings yet. Saved videos go to ${library.folderDescription}.")
      else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.id }) { item ->
          VideoRow(
            item = item,
            library = library,
            onDelete = { toDelete = item },
          )
        }
      }
    }
  }

  toDelete?.let { item ->
    AlertDialog(
      onDismissRequest = { toDelete = null },
      title = { Text("Delete video?") },
      text = { Text(item.name) },
      confirmButton = {
        TextButton(onClick = {
          toDelete = null
          scope.launch {
            library.delete(item)
            refresh++
          }
        }) { Text("Delete") }
      },
      dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun VideoRow(item: VideoItem, library: VideoLibrary, onDelete: () -> Unit) {
  val thumb by produceState<ImageBitmap?>(null, item.id) {
    value = runCatching { library.thumbnail(item) }.getOrNull()
  }
  Card(Modifier.fillMaxWidth().clickable { library.open(item) }) {
    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(
        Modifier.size(width = 96.dp, height = 64.dp).clip(RoundedCornerShape(8.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = thumb
        if (bmp != null) {
          Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
          Icon(Icons.Filled.PlayArrow, contentDescription = null)
        }
      }
      Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        Text(
          "${formatElapsed(item.durationMs)}  •  ${formatSize(item.sizeBytes)}",
          style = MaterialTheme.typography.bodySmall,
        )
        Text(item.dateText, style = MaterialTheme.typography.bodySmall)
      }
      IconButton(onClick = { library.share(item) }) { Icon(Icons.Filled.Share, contentDescription = "Share") }
      IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
    }
  }
}
