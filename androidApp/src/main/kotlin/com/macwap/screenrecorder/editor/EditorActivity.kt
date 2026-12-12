package com.macwap.screenrecorder.editor

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.macwap.screenrecorder.service.VideoSaver
import com.macwap.screenrecorder.model.ThemeMode
import com.macwap.screenrecorder.ui.AppTheme
import com.macwap.screenrecorder.ui.GlassCard
import com.macwap.screenrecorder.ui.GradientButton
import com.macwap.screenrecorder.ui.Palette
import com.macwap.screenrecorder.ui.SectionLabel
import com.macwap.screenrecorder.ui.Segmented
import com.macwap.screenrecorder.ui.formatElapsed
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Simple editor: keep or remove a part of the video, change its speed and join more clips.
 * The result is saved as a new video; the original stays as it is.
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class EditorActivity : ComponentActivity() {

  companion object {
    fun start(context: Context, uri: Uri) {
      context.startActivity(
        Intent(context, EditorActivity::class.java).setData(uri)
          .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    }
  }

  enum class CutMode(val label: String) { KEEP("Keep part"), REMOVE("Remove part") }

  class Clip(val uri: Uri, val durationMs: Long, val name: String)

  private val main = Handler(Looper.getMainLooper())
  private var player: ExoPlayer? = null
  private var transformer: Transformer? = null

  private val clips = mutableStateListOf<Clip>()
  private var range by mutableStateOf(0f..1f)
  private var cutMode by mutableStateOf(CutMode.KEEP)
  private var speed by mutableFloatStateOf(1f)
  private var progress by mutableStateOf<Float?>(null)
  private var status by mutableStateOf<String?>(null)

  private val addPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      val clip = loadClip(uri)
      if (clip != null) clips.add(clip) else status = "Could not open that video"
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    val uri = intent?.data
    val first = uri?.let { loadClip(it) }
    if (first == null) {
      finish()
      return
    }
    clips += first
    player = ExoPlayer.Builder(this).build().apply {
      setMediaItem(MediaItem.fromUri(first.uri))
      prepare()
    }
    // The editor stays dark, like most video editors, so the footage stands out.
    setContent { AppTheme(ThemeMode.DARK) { EditorScreen() } }
  }

  override fun onStop() {
    super.onStop()
    player?.pause()
  }

  override fun onDestroy() {
    main.removeCallbacksAndMessages(null)
    transformer?.cancel()
    player?.release()
    player = null
    super.onDestroy()
  }

  private fun loadClip(uri: Uri): Clip? = runCatching {
    val r = MediaMetadataRetriever()
    try {
      r.setDataSource(this, uri)
      val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
      if (dur <= 0) return null
      val name = uri.lastPathSegment ?: "video"
      Clip(uri, dur, name)
    } finally {
      r.release()
    }
  }.getOrNull()

  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  private fun EditorScreen() {
    val firstClip = clips.first()
    val startMs = (range.start * firstClip.durationMs).toLong()
    val endMs = (range.endInclusive * firstClip.durationMs).toLong()
    Box(Modifier.fillMaxSize().background(Palette.Background)) {
      Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
          .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            "Close",
            color = Palette.TextDim,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { finish() }.padding(8.dp),
          )
          Spacer(Modifier.weight(1f))
          Text("Edit video", color = Palette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
          Spacer(Modifier.weight(1f))
          Spacer(Modifier.padding(horizontal = 24.dp))
        }
        AndroidView(
          factory = { ctx ->
            PlayerView(ctx).apply {
              layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
              this.player = this@EditorActivity.player
            }
          },
          modifier = Modifier.fillMaxWidth().aspectRatio(9f / 12f).clip(RoundedCornerShape(18.dp)).background(Color.Black),
        )

        Column {
          SectionLabel("Trim or cut")
          GlassCard {
            Segmented(CutMode.entries.toList(), cutMode, { it.label }) { cutMode = it }
            Spacer(Modifier.height(12.dp))
            RangeSlider(
              value = range,
              onValueChange = { r ->
                val moved = if (r.start != range.start) r.start else r.endInclusive
                range = r
                player?.seekTo((moved * firstClip.durationMs).toLong())
              },
              colors = SliderDefaults.colors(
                thumbColor = Palette.Accent,
                activeTrackColor = if (cutMode == CutMode.KEEP) Palette.Accent else Palette.TextDim,
                inactiveTrackColor = if (cutMode == CutMode.KEEP) Palette.Stroke else Palette.Accent,
              ),
            )
            Row(Modifier.fillMaxWidth()) {
              Text(formatElapsed(startMs), color = Palette.Text, fontSize = 13.sp)
              Spacer(Modifier.weight(1f))
              Text(formatElapsed(endMs), color = Palette.Text, fontSize = 13.sp)
            }
            Text(
              if (cutMode == CutMode.KEEP) "Only the part between the two handles is kept."
              else "The part between the two handles is taken out, the rest is joined.",
              color = Palette.TextDim,
              fontSize = 12.sp,
              modifier = Modifier.padding(top = 6.dp),
            )
          }
        }

        Column {
          SectionLabel("Speed")
          GlassCard {
            Segmented(listOf(0.5f, 1f, 1.5f, 2f), speed, { when (it) { 0.5f -> "0.5x"; 1f -> "Normal"; 1.5f -> "1.5x"; else -> "2x" } }) { speed = it }
          }
        }

        Column {
          SectionLabel("Join clips")
          GlassCard {
            clips.forEachIndexed { i, c ->
              Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}.", color = Palette.TextDim, fontSize = 13.sp)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(
                  if (i == 0) "This video" else "Added clip",
                  color = Palette.Text,
                  fontSize = 14.sp,
                  modifier = Modifier.weight(1f),
                )
                Text(formatElapsed(c.durationMs), color = Palette.TextDim, fontSize = 13.sp)
                if (i > 0) {
                  Text(
                    "Remove",
                    color = Palette.Accent,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 10.dp).clip(RoundedCornerShape(8.dp))
                      .clickable { clips.removeAt(i) }.padding(6.dp),
                  )
                }
              }
            }
            Text(
              "+ Add a clip at the end",
              color = Palette.Accent,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
              modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).clickable {
                runCatching {
                  addPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }.onFailure { status = "No video picker on this device" }
              }.padding(8.dp),
            )
          }
        }

        val p = progress
        if (p != null) {
          LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth(), color = Palette.Accent)
        }
        status?.let { Text(it, color = Palette.TextDim, fontSize = 13.sp) }
        GradientButton(
          if (p != null) "Saving ${(p * 100).toInt()}%" else "Save as new video",
          enabled = p == null,
        ) { export(startMs, endMs) }
        Spacer(Modifier.height(24.dp))
      }
    }
  }

  private fun clipped(uri: Uri, from: Long, to: Long): MediaItem =
    MediaItem.Builder().setUri(uri).setClippingConfiguration(
      MediaItem.ClippingConfiguration.Builder().setStartPositionMs(from).setEndPositionMs(to).build(),
    ).build()

  private fun edited(item: MediaItem): EditedMediaItem {
    val b = EditedMediaItem.Builder(item)
    if (speed != 1f) {
      val sonic = SonicAudioProcessor().apply {
        setSpeed(speed)
        setPitch(1f)
      }
      b.setEffects(Effects(listOf<AudioProcessor>(sonic), listOf(SpeedChangeEffect(speed))))
    }
    return b.build()
  }

  private fun export(startMs: Long, endMs: Long) {
    val first = clips.first()
    val parts = mutableListOf<MediaItem>()
    when (cutMode) {
      CutMode.KEEP -> {
        if (endMs - startMs < 300) {
          status = "Choose a longer part"
          return
        }
        parts += clipped(first.uri, startMs, endMs)
      }
      CutMode.REMOVE -> {
        if (startMs > 300) parts += clipped(first.uri, 0, startMs)
        if (first.durationMs - endMs > 300) parts += clipped(first.uri, endMs, first.durationMs)
        if (parts.isEmpty()) {
          status = "That would remove the whole video"
          return
        }
      }
    }
    clips.drop(1).forEach { parts += MediaItem.fromUri(it.uri) }

    val out = File(cacheDir, "SRL_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + "_edit.mp4")
    val composition = Composition.Builder(EditedMediaItemSequence(parts.map { edited(it) })).build()
    player?.pause()
    status = null
    progress = 0f
    val t = Transformer.Builder(this)
      .addListener(object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
          main.removeCallbacksAndMessages(null)
          progress = 1f
          Thread {
            val uri = runCatching { VideoSaver.publish(this@EditorActivity, out) }.getOrNull()
            main.post {
              progress = null
              status = if (uri != null) "Saved as a new video in Movies/${VideoSaver.FOLDER}" else "Could not save the video"
              if (uri != null) {
                setResult(RESULT_OK)
              }
            }
          }.start()
        }

        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
          main.removeCallbacksAndMessages(null)
          progress = null
          out.delete()
          status = "Could not make the video: ${exportException.message ?: "error ${exportException.errorCode}"}"
        }
      })
      .build()
    transformer = t
    runCatching { t.start(composition, out.absolutePath) }.onFailure {
      progress = null
      status = "Could not start: ${it.message}"
      return
    }
    val holder = ProgressHolder()
    val poll = object : Runnable {
      override fun run() {
        if (progress == null) return
        if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) progress = holder.progress / 100f
        main.postDelayed(this, 300)
      }
    }
    main.postDelayed(poll, 300)
  }
}
