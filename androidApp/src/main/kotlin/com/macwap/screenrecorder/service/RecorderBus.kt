package com.macwap.screenrecorder.service

import com.macwap.screenrecorder.model.RecorderState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Process-wide recorder state shared by the service, the UI, the tile and the overlays. */
object RecorderBus {
  private val _state = MutableStateFlow(RecorderState())
  val state: StateFlow<RecorderState> = _state.asStateFlow()

  fun update(transform: (RecorderState) -> RecorderState) = _state.update(transform)

  fun message(text: String) = _state.update { it.copy(message = text) }

  /** Back to idle, keeping the saved counter and any pending message. */
  fun reset(screenReady: Boolean = false) =
    _state.update { RecorderState(savedCount = it.savedCount, message = it.message, screenReady = screenReady) }
}
