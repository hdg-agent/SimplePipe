package com.hdg.simplepipe.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.player.PlayerConnection
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Gives the player screens the app's [Player], once connected to the playback service. */
class PlayerViewModel(
    connection: PlayerConnection,
    settings: SettingsRepository,
) : ViewModel() {
    val player: StateFlow<Player?> =
        flow<Player?> { emit(connection.controller()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /** Whether leaving the app while a video plays shrinks it to picture-in-picture. */
    val autoPictureInPicture: StateFlow<Boolean> =
        settings.settings
            .map { it.autoPictureInPicture }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initialValue = false)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
