package com.hdg.simplepipe.core.player

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.hdg.simplepipe.core.data.PlaybackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps the library in step with the player: records each video that starts in the history,
 * resumes it where it was left, and saves the position while it plays, when it pauses and when
 * the player moves to another video. Runs on the player's application thread.
 */
internal class PlaybackTracker(
    private val player: Player,
    private val repository: PlaybackRepository,
    private val scope: CoroutineScope,
) : Player.Listener {
    /** The last position seen for the current video, saved when the player leaves it. */
    private var current: Progress? = null
    private var ticker: Job? = null

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        val previous = current
        if (previous != null) {
            // A video that ended on its own was played to the end; for other transitions the
            // last sampled position is the best known.
            val finished = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            save(if (finished) previous.copy(positionMs = previous.durationMs) else previous)
        }
        current = mediaItem?.let { Progress(it.mediaId, positionMs = 0, durationMs = C.TIME_UNSET) }
        if (mediaItem != null && reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) start(mediaItem)
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        ticker?.cancel()
        if (isPlaying) {
            ticker =
                scope.launch {
                    while (isActive) {
                        delay(SAVE_INTERVAL_MS)
                        sample()?.let(::save)
                    }
                }
        } else {
            sample()?.let(::save)
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
            current?.let { save(it.copy(positionMs = it.durationMs)) }
        }
    }

    /** Saves the current position, e.g. before the service stops. */
    fun saveNow() {
        sample()?.let(::save)
    }

    private fun start(mediaItem: MediaItem) {
        val url = mediaItem.mediaId
        scope.launch {
            val resumeAtMs = repository.start(mediaItem.toVideoItem())
            // Only jump if the user has not moved on or seeked meanwhile, nor asked for a start
            // (a link with a time).
            if (resumeAtMs > 0 &&
                mediaItem.requestedStartMs == null &&
                player.currentMediaItem?.mediaId == url &&
                player.currentPosition < resumeAtMs
            ) {
                player.seekTo(resumeAtMs)
            }
        }
    }

    private fun sample(): Progress? {
        val mediaId = player.currentMediaItem?.mediaId ?: return null
        val sampled = Progress(mediaId, player.currentPosition, player.duration)
        if (current?.url == mediaId) current = sampled
        return sampled
    }

    private fun save(progress: Progress) {
        if (progress.durationMs == C.TIME_UNSET || progress.durationMs <= 0) return
        scope.launch { repository.savePosition(progress.url, progress.positionMs, progress.durationMs) }
    }

    private data class Progress(
        val url: String,
        val positionMs: Long,
        val durationMs: Long,
    )

    private companion object {
        const val SAVE_INTERVAL_MS = 5_000L
    }
}
