package com.hdg.simplepipe.core.player

import androidx.media3.common.Player

/**
 * Plays twice as fast for a moment, e.g. while a finger holds the video, then goes back to the
 * speed from before. Shared by the screens and the playback service (same process), so that
 * [PlaybackDefaults] does not remember the boosted speed as the user's choice.
 * Main thread only, like the players.
 */
class SpeedBoost {
    private var player: Player? = null
    private var normalSpeed = 1f

    val isActive: Boolean
        get() = player != null

    /**
     * Speeds [player] up until [stop]. Returns false, and changes nothing, when it is not playing,
     * plays a live stream or is already as fast.
     */
    fun start(player: Player): Boolean {
        val speed = player.playbackParameters.speed
        if (isActive || !player.isPlaying || player.isCurrentMediaItemLive || speed >= SPEED) return false
        normalSpeed = speed
        this.player = player
        player.setPlaybackSpeed(SPEED)
        return true
    }

    /** Goes back to the speed from before [start]; does nothing without a boost. */
    fun stop() {
        val boosted = player ?: return
        player = null
        boosted.setPlaybackSpeed(normalSpeed)
    }

    companion object {
        const val SPEED = 2f
    }
}
