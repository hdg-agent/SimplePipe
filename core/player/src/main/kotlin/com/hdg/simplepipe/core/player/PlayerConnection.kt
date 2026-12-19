package com.hdg.simplepipe.core.player

import android.content.ComponentName
import android.content.Context
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.guava.await

/**
 * The app's connection to [PlaybackService]. Screens get the shared [MediaController] with
 * [controller]; it is created on first use and lives as long as the process, like the queue.
 * Call from the main thread.
 */
class PlayerConnection(
    private val context: Context,
) {
    private var future: ListenableFuture<MediaController>? = null

    suspend fun controller(): MediaController {
        val pending =
            future?.takeUnless { it.isDone && !it.isSuccessfulController() }
                ?: MediaController
                    .Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java)))
                    .buildAsync()
                    .also { future = it }
        return pending.await()
    }

    /**
     * Replaces the queue with [videos] and plays the one at [startIndex], from [startPositionMs]
     * when given (a link with a time), else from its saved position.
     */
    suspend fun play(
        videos: List<VideoItem>,
        startIndex: Int = 0,
        startPositionMs: Long? = null,
    ) {
        if (videos.isEmpty()) return
        val items =
            videos.mapIndexed { index, video ->
                video.toMediaItem(startPositionMs.takeIf { index == startIndex })
            }
        controller().run {
            // The service resumes each video at its saved position, unless a start was asked for.
            setMediaItems(items, startIndex, startPositionMs ?: 0)
            prepare()
            play()
        }
    }

    /** Adds [video] after the playing one. */
    suspend fun playNext(video: VideoItem) {
        controller().run {
            if (mediaItemCount == 0) {
                setMediaItem(video.toMediaItem())
                prepare()
            } else {
                addMediaItem(currentMediaItemIndex + 1, video.toMediaItem())
            }
        }
    }

    /** Adds [video] at the end of the queue. */
    suspend fun enqueue(video: VideoItem) {
        controller().run {
            addMediaItem(video.toMediaItem())
            if (mediaItemCount == 1) prepare()
        }
    }

    private fun ListenableFuture<MediaController>.isSuccessfulController(): Boolean =
        runCatching { get().isConnected }.getOrDefault(false)
}
