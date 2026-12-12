package com.macwap.screenrecorder.service

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Remembers whether the "Record screen" tile is in the quick settings panel. */
object TileStatus {
  private const val PREFS = "tile"
  private const val KEY = "added"
  private val _added = MutableStateFlow(false)
  val added: StateFlow<Boolean> = _added.asStateFlow()

  fun load(context: Context) {
    _added.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)
  }

  fun set(context: Context, value: Boolean) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    _added.value = value
  }
}
