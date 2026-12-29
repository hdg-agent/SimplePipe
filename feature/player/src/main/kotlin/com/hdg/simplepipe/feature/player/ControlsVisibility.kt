package com.hdg.simplepipe.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay

/**
 * Whether the controls cover the video. Pausing hides them at once, to look at the picture; a
 * tap shows them again, and they hide after a few seconds, playing or paused. They always show
 * while the video loads and once it has ended, when there is nothing else to look at.
 */
@Stable
internal class ControlsVisibility(
    private val state: PlayerState,
) {
    private var requested by mutableStateOf(true)

    /** Whether a finger is on the seek bar, which must not disappear under it. */
    var isScrubbing by mutableStateOf(false)

    val isVisible: Boolean
        get() = requested || isScrubbing || !(state.isPlaying || state.isPaused)

    fun toggle() {
        requested = !requested
    }

    fun hide() {
        requested = false
    }
}

@Composable
internal fun rememberControlsVisibility(state: PlayerState): ControlsVisibility {
    val controls = remember(state) { ControlsVisibility(state) }
    LaunchedEffect(controls) {
        var wasPlaying = state.isPlaying
        snapshotFlow { state.isPlaying to state.isPaused }.collect { (isPlaying, isPaused) ->
            if (wasPlaying && isPaused) controls.hide()
            wasPlaying = isPlaying
        }
    }
    val canHide = (state.isPlaying || state.isPaused) && !controls.isScrubbing
    // While paused, every action (seeking, for instance) starts the delay again. While playing,
    // events also come from the video itself, such as subtitle lines, and do not count.
    val lastAction = if (state.isPaused) state.revision else 0
    LaunchedEffect(controls, controls.isVisible, canHide, lastAction) {
        if (controls.isVisible && canHide) {
            delay(CONTROLS_TIMEOUT_MS)
            controls.hide()
        }
    }
    return controls
}

private const val CONTROLS_TIMEOUT_MS = 3_000L
