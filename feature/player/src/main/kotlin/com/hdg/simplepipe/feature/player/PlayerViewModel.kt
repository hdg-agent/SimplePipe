package com.hdg.simplepipe.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.player.PlayerConnection
import com.hdg.simplepipe.core.player.SpeedBoost
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Gives the player screens the app's [Player], once connected to the playback service. */
class PlayerViewModel(
    connection: PlayerConnection,
    private val settings: SettingsRepository,
    val speedBoost: SpeedBoost,
) : ViewModel() {
    val player: StateFlow<Player?> =
        flow<Player?> { emit(connection.controller()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /** Whether leaving the app while a video plays shrinks it to picture-in-picture. */
    val autoPictureInPicture: StateFlow<Boolean> =
        settings.settings
            .map { it.autoPictureInPicture }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initialValue = false)

    /** Whether the video glows in its own colors around it (ambient mode). */
    val ambientMode: StateFlow<Boolean> =
        settings.settings
            .map { it.ambientMode }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initialValue = false)

    /** Whether the next video of the queue starts when one ends. */
    val autoplayNext: StateFlow<Boolean> =
        settings.settings
            .map { it.autoplayNext }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initialValue = true)

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch { settings.setAutoplayNext(enabled) }
    }

    /** The subtitle language of the settings, shown by default and translated to when missing. */
    val subtitleLanguage: StateFlow<String?> =
        settings.settings
            .map { it.subtitleLanguage }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initialValue = null)

    fun setSubtitleLanguage(language: String?) {
        viewModelScope.launch { settings.setSubtitleLanguage(language) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
