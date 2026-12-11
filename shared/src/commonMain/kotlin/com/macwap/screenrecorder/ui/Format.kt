package com.macwap.screenrecorder.ui

fun formatElapsed(ms: Long): String {
  val total = (ms / 1000).coerceAtLeast(0)
  val h = total / 3600
  val m = (total % 3600) / 60
  val s = total % 60
  return if (h > 0) "$h:${two(m)}:${two(s)}" else "${two(m)}:${two(s)}"
}

fun formatSize(bytes: Long): String {
  if (bytes < 1024) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024) return "${oneDecimal(kb)} KB"
  val mb = kb / 1024.0
  if (mb < 1024) return "${oneDecimal(mb)} MB"
  return "${oneDecimal(mb / 1024.0)} GB"
}

private fun two(v: Long): String = if (v < 10) "0$v" else "$v"

private fun oneDecimal(v: Double): String {
  val tenths = kotlin.math.round(v * 10).toLong()
  return "${tenths / 10}.${tenths % 10}"
}
