package com.macwap.screenrecorder.stream

import android.content.Context
import android.media.MediaCodec
import com.pedro.common.AudioCodec
import com.pedro.common.ConnectChecker
import com.pedro.common.VideoCodec
import com.pedro.encoder.input.sources.audio.AudioSource
import com.pedro.encoder.input.sources.video.VideoSource
import com.pedro.library.base.StreamBase
import com.pedro.library.util.streamclient.RtmpStreamClient
import com.pedro.library.util.streamclient.StreamBaseClient
import com.pedro.library.util.streamclient.StreamClientListener
import com.pedro.rtmp.rtmp.RtmpClient
import java.nio.ByteBuffer

/**
 * One encoder, several RTMP servers. The main server reports to [connectChecker];
 * each extra server has its own checker, so a problem on one does not end the others.
 */
class MultiStream(
  context: Context,
  connectChecker: ConnectChecker,
  videoSource: VideoSource,
  audioSource: AudioSource,
) : StreamBase(context, videoSource, audioSource) {

  class Extra(val name: String, val url: String, val client: RtmpClient)

  private val listener = object : StreamClientListener {
    override fun onRequestKeyframe() {
      requestKeyframe()
    }
  }
  private val primary = RtmpClient(connectChecker)
  private val primaryClient = RtmpStreamClient(primary, listener)
  private val extras = mutableListOf<Extra>()
  private val all: List<RtmpClient> get() = listOf(primary) + extras.map { it.client }

  /** Adds another server. Call before [startStream]. */
  fun addExtra(name: String, url: String, checker: ConnectChecker): RtmpClient {
    val c = RtmpClient(checker)
    c.setReTries(10)
    extras += Extra(name, url, c)
    return c
  }

  val extraCount: Int get() = extras.size

  /** Tries to reconnect an extra server; false when it gave up. */
  fun retryExtra(client: RtmpClient, reason: String): Boolean {
    val ok = client.shouldRetry(reason)
    if (ok) {
      requestKeyframe()
      client.reConnect(5000)
    }
    return ok
  }

  override fun getStreamClient(): StreamBaseClient = primaryClient

  override fun setVideoCodecImp(codec: VideoCodec) {
    all.forEach { it.setVideoCodec(codec) }
  }

  override fun setAudioCodecImp(codec: AudioCodec) {
    all.forEach { it.setAudioCodec(codec) }
  }

  override fun onAudioInfoImp(sampleRate: Int, isStereo: Boolean) {
    all.forEach { it.setAudioInfo(sampleRate, isStereo) }
  }

  override fun onVideoInfoImp(sps: ByteBuffer, pps: ByteBuffer?, vps: ByteBuffer?) {
    all.forEach { it.setVideoInfo(sps.duplicate(), pps?.duplicate(), vps?.duplicate()) }
  }

  override fun startStreamImp(endPoint: String) {
    val res = getVideoResolution()
    val fps = getVideoFps()
    primary.setVideoResolution(res.width, res.height)
    primary.setFps(fps)
    primary.connect(endPoint)
    extras.forEach {
      it.client.setVideoResolution(res.width, res.height)
      it.client.setFps(fps)
      it.client.connect(it.url)
    }
  }

  override fun stopStreamImp() {
    all.forEach { runCatching { it.disconnect() } }
  }

  override fun getVideoDataImp(videoBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
    val copies = extras.map { videoBuffer.duplicate() }
    primary.sendVideo(videoBuffer, info)
    extras.forEachIndexed { i, e -> if (e.client.isStreaming) e.client.sendVideo(copies[i], info) }
  }

  override fun getAudioDataImp(audioBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
    val copies = extras.map { audioBuffer.duplicate() }
    primary.sendAudio(audioBuffer, info)
    extras.forEachIndexed { i, e -> if (e.client.isStreaming) e.client.sendAudio(copies[i], info) }
  }
}
