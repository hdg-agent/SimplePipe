package com.hdg.simplepipe.feature.player

import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn

/**
 * Keeps the screen on while a video plays or loads where this modifier is shown. Paused, ended
 * and failed videos let the screen turn off after the device's usual delay.
 */
internal fun Modifier.keepScreenOnDuringPlayback(state: PlayerState): Modifier =
    if (state.showsPlay) this else keepScreenOn()
