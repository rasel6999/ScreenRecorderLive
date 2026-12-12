package com.macwap.screenrecorder.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

  val list = items
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 160.dp),
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(span = { GridItemSpan(maxLineSpan) }) {
      Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text("My videos", style = GradientTitle)
          val count = list?.size ?: 0
          Text(
            if (list == null) "Loading…" else "$count video${if (count == 1) "" else "s"}  ·  ${formatSize(list.sumOf { it.sizeBytes })}",
            color = Palette.TextDim,
            fontSize = 13.sp,
          )
        }
        HeaderButton(AppIcons.Folder, "Open folder") { library.openFolder() }
        Spacer(Modifier.size(8.dp))
        HeaderButton(Icons.Filled.Refresh, "Refresh") { refresh++ }
      }
    }
    if (list != null && list.isEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }) { EmptyState(library.folderDescription) }
    }
    if (list != null) {
      items(list, key = { it.id }) { item ->
        VideoCard(item, library, onDelete = { toDelete = item })
      }
    }
  }

  toDelete?.let { item ->
    AlertDialog(
      onDismissRequest = { toDelete = null },
      containerColor = Palette.Surface,
      title = { Text("Delete this video?", color = Palette.Text) },
      text = { Text(item.name, color = Palette.TextDim) },
      confirmButton = {
        TextButton(onClick = {
          toDelete = null
          scope.launch {
            library.delete(item)
            refresh++
          }
        }) { Text("Delete", color = Palette.Accent) }
      },
      dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel", color = Palette.TextDim) } },
    )
  }
}

@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
  Box(
    Modifier.size(42.dp).clip(CircleShape).background(Palette.SurfaceHigh).border(1.dp, Palette.Stroke, CircleShape)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = label, tint = Palette.Text, modifier = Modifier.size(20.dp))
  }
}

@Composable
private fun EmptyState(folder: String) {
  GlassCard(Modifier.padding(top = 24.dp)) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      IconBadge(AppIcons.Movie, Palette.Accent, 64.dp)
    }
    Spacer(Modifier.height(14.dp))
    Text("No videos yet", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(
      "Your recordings show up here. They are saved to $folder.",
      color = Palette.TextDim,
      fontSize = 13.sp,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
  }
}

@Composable
private fun VideoCard(item: VideoItem, library: VideoLibrary, onDelete: () -> Unit) {
  val thumb by produceState<ImageBitmap?>(null, item.id) {
    value = runCatching { library.thumbnail(item) }.getOrNull()
  }
  val shape = RoundedCornerShape(20.dp)
  Column(
    Modifier.clip(shape).background(Palette.SurfaceHigh).border(1.dp, Palette.Stroke, shape),
  ) {
    Box(
      Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(Color(0xFF101018)).clickable { library.open(item) },
      contentAlignment = Alignment.Center,
    ) {
      val bmp = thumb
      if (bmp != null) {
        Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      }
      Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000)))),
      )
      Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color(0x66000000)).border(1.dp, Color(0x55FFFFFF), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(24.dp))
      }
      Text(
        formatElapsed(item.durationMs),
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
          .clip(RoundedCornerShape(6.dp)).background(Color(0x99000000)).padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
    Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 4.dp)) {
      Text(item.name, color = Palette.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          "${formatSize(item.sizeBytes)}  ·  ${item.dateText}",
          color = Palette.TextDim,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (library.canEdit) SmallIcon(Icons.Filled.Edit, "Edit") { library.edit(item) }
        SmallIcon(Icons.Filled.Share, "Share") { library.share(item) }
        SmallIcon(Icons.Filled.Delete, "Delete") { onDelete() }
      }
    }
  }
}

@Composable
private fun SmallIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
  Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
    Icon(icon, contentDescription = label, tint = Palette.TextDim, modifier = Modifier.size(18.dp))
  }
}
