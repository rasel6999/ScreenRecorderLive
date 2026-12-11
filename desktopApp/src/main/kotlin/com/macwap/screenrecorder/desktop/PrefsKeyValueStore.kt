package com.macwap.screenrecorder.desktop

import com.macwap.screenrecorder.data.KeyValueStore
import java.util.prefs.Preferences

class PrefsKeyValueStore : KeyValueStore {
  private val prefs = Preferences.userRoot().node("com/macwap/screenrecorder")

  override fun getString(key: String, default: String): String = prefs.get(key, default)
  override fun putString(key: String, value: String) { prefs.put(key, value); flush() }
  override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
  override fun putInt(key: String, value: Int) { prefs.putInt(key, value); flush() }
  override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
  override fun putBoolean(key: String, value: Boolean) { prefs.putBoolean(key, value); flush() }

  private fun flush() = runCatching { prefs.flush() }
}
