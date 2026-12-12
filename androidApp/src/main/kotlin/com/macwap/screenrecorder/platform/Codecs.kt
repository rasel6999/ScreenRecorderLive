package com.macwap.screenrecorder.platform

import android.media.MediaCodecList
import android.media.MediaFormat

/** Checks what the phone's hardware video encoders can do. */
object Codecs {
  val hasHevcEncoder: Boolean by lazy {
    runCatching {
      MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
        info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) } &&
          !info.name.startsWith("OMX.google.", ignoreCase = true) && !info.name.startsWith("c2.android.", ignoreCase = true)
      }
    }.getOrDefault(false)
  }
}
