package com.hdg.simplepipe.core.player

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Keeps the speed and the fixed video height that the user last chose, across videos and app
 * restarts: [restore] applies them from the settings when the service starts, and every later
 * change made on the player (from the app, the notification or another controller) is saved,
 * except the momentary speed of a [SpeedBoost].
 * Runs on the player's application thread.
 */
internal class PlaybackDefaults(
    private val player: Player,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val speedBoost: SpeedBoost,
) : Player.Listener {
    private var savedSpeed: Float? = null
    private var savedHeight: Int? = null
    private var restored = false

    fun restore() {
        scope.launch {
            val current = settings.current()
            savedSpeed = current.playbackSpeed
            savedHeight = current.videoHeight
            player.setPlaybackSpeed(current.playbackSpeed)
            current.videoHeight?.let { height ->
                player.trackSelectionParameters = player.trackSelectionParameters.withVideoHeight(height)
            }
            restored = true
        }
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        val speed = playbackParameters.speed
        if (!restored || speedBoost.isActive || speed == savedSpeed) return
        savedSpeed = speed
        scope.launch { settings.setPlaybackSpeed(speed) }
    }

    override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) {
        val height = parameters.videoHeight()
        if (!restored || height == savedHeight) return
        savedHeight = height
        scope.launch { settings.setVideoHeight(height) }
    }
}
