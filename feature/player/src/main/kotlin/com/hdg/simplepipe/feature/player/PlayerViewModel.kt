package com.hdg.simplepipe.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.hdg.simplepipe.core.player.PlayerConnection
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/** Gives the player screens the app's [Player], once connected to the playback service. */
class PlayerViewModel(
    connection: PlayerConnection,
) : ViewModel() {
    val player: StateFlow<Player?> =
        flow<Player?> { emit(connection.controller()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)
}
