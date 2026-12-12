package com.macwap.screenrecorder.service

import android.graphics.Bitmap
import java.io.OutputStream

/**
 * Small animated GIF writer. Every frame uses one fixed 252 colour palette
 * (6 reds, 7 greens, 6 blues) with ordered dithering, which is fast and looks fine for screens.
 */
class GifEncoder(private val out: OutputStream, private val width: Int, private val height: Int, private val delayMs: Int) {

  private val palette = ByteArray(256 * 3).also { p ->
    var i = 0
    for (r in 0 until 6) for (g in 0 until 7) for (b in 0 until 6) {
      p[i * 3] = (r * 255 / 5).toByte()
      p[i * 3 + 1] = (g * 255 / 6).toByte()
      p[i * 3 + 2] = (b * 255 / 5).toByte()
      i++
    }
  }

  private val bayer = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

  fun start() {
    out.write("GIF89a".toByteArray())
    short(width)
    short(height)
    out.write(0xF7) // global colour table, 256 entries
    out.write(0)
    out.write(0)
    out.write(palette)
    // Loop forever.
    out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
    out.write("NETSCAPE2.0".toByteArray())
    out.write(byteArrayOf(3, 1, 0, 0, 0))
  }

  fun addFrame(bitmap: Bitmap) {
    val px = IntArray(width * height)
    bitmap.getPixels(px, 0, width, 0, 0, width, height)
    val idx = ByteArray(px.size)
    for (y in 0 until height) {
      for (x in 0 until width) {
        val c = px[y * width + x]
        val d = bayer[(y and 3) * 4 + (x and 3)] - 8
        val r = (((c shr 16) and 0xFF) + d * 3).coerceIn(0, 255)
        val g = (((c shr 8) and 0xFF) + d * 3).coerceIn(0, 255)
        val b = ((c and 0xFF) + d * 3).coerceIn(0, 255)
        val ri = (r * 5 + 127) / 255
        val gi = (g * 6 + 127) / 255
        val bi = (b * 5 + 127) / 255
        idx[y * width + x] = (ri * 42 + gi * 6 + bi).toByte()
      }
    }
    // Graphic control: delay in hundredths of a second.
    out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0))
    short((delayMs / 10).coerceAtLeast(2))
    out.write(0)
    out.write(0)
    // Image descriptor.
    out.write(0x2C)
    short(0)
    short(0)
    short(width)
    short(height)
    out.write(0)
    lzw(idx)
  }

  fun finish() {
    out.write(0x3B)
    out.flush()
  }

  private fun short(v: Int) {
    out.write(v and 0xFF)
    out.write((v shr 8) and 0xFF)
  }

  /** Standard GIF LZW with 8 bit codes and sub-blocks of up to 255 bytes. */
  private fun lzw(data: ByteArray) {
    val minCode = 8
    out.write(minCode)
    val clear = 1 shl minCode
    val eoi = clear + 1
    val block = ByteArray(255)
    var blockLen = 0
    var bitBuf = 0
    var bitCount = 0
    var codeSize = minCode + 1
    var next = eoi + 1
    val dict = HashMap<Int, Int>(8192)

    fun emit(code: Int) {
      bitBuf = bitBuf or (code shl bitCount)
      bitCount += codeSize
      while (bitCount >= 8) {
        block[blockLen++] = (bitBuf and 0xFF).toByte()
        bitBuf = bitBuf ushr 8
        bitCount -= 8
        if (blockLen == 255) {
          out.write(255)
          out.write(block, 0, 255)
          blockLen = 0
        }
      }
    }

    emit(clear)
    if (data.isEmpty()) {
      emit(eoi)
    } else {
      var prefix = data[0].toInt() and 0xFF
      for (i in 1 until data.size) {
        val k = data[i].toInt() and 0xFF
        val key = (prefix shl 8) or k
        val found = dict[key]
        if (found != null) {
          prefix = found
          continue
        }
        emit(prefix)
        if (next < 4096) {
          dict[key] = next++
          if (next > (1 shl codeSize) && codeSize < 12) codeSize++
        } else {
          emit(clear)
          dict.clear()
          codeSize = minCode + 1
          next = eoi + 1
        }
        prefix = k
      }
      emit(prefix)
      emit(eoi)
    }
    if (bitCount > 0) {
      block[blockLen++] = (bitBuf and 0xFF).toByte()
      if (blockLen == 255) {
        out.write(255)
        out.write(block, 0, 255)
        blockLen = 0
      }
    }
    if (blockLen > 0) {
      out.write(blockLen)
      out.write(block, 0, blockLen)
    }
    out.write(0)
  }
}
