package com.hdg.simplepipe.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.hdg.simplepipe.core.extractor.model.VideoItem

/**
 * Playback actions available from any list. The app provides the implementation, which
 * drives the player and opens the player screen; lists only describe what to play.
 */
interface VideoPlayback {
    /**
     * Replaces the queue with [queue] and plays the video at [startIndex], from
     * [startPositionMs] when given (a link with a time), else from where the user left it.
     */
    fun play(
        queue: List<VideoItem>,
        startIndex: Int,
        startPositionMs: Long? = null,
    )

    /** Inserts [video] after the playing one. */
    fun playNext(video: VideoItem)

    /** Appends [video] to the queue. */
    fun enqueue(video: VideoItem)
}

/** Does nothing: previews and tests run without a player. */
private object NoVideoPlayback : VideoPlayback {
    override fun play(
        queue: List<VideoItem>,
        startIndex: Int,
        startPositionMs: Long?,
    ) = Unit

    override fun playNext(video: VideoItem) = Unit

    override fun enqueue(video: VideoItem) = Unit
}

/** The app's [VideoPlayback], like `LocalUriHandler` for links. */
val LocalVideoPlayback = staticCompositionLocalOf<VideoPlayback> { NoVideoPlayback }
