package com.hdg.simplepipe.core.data

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.data.model.VideoState
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * What the player stores: the watch history, resume positions and the watched state of videos
 * played to the end.
 */
class PlaybackRepository(
    private val database: SimplePipeDatabase,
    private val history: HistoryRepository,
    /** Whether the watch history is kept; resume positions and watched states are kept either way. */
    private val recordHistory: suspend () -> Boolean = { true },
    /** Whether videos resume where they were left; otherwise they start from the beginning. */
    private val resumePlayback: suspend () -> Boolean = { true },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val stateDao = database.videoStateDao()

    /**
     * The watched state and position of the videos among [urls] that the user watched or
     * started, by URL; the others are absent. For lists from YouTube, such as a channel's videos.
     */
    fun observeStates(urls: List<String>): Flow<Map<String, VideoState>> =
        if (urls.isEmpty()) {
            flowOf(emptyMap())
        } else {
            // SQLite limits the number of bound parameters: long lists are queried in chunks.
            combine(urls.distinct().chunked(MAX_URLS_PER_QUERY).map(stateDao::observeByUrls)) { chunks ->
                chunks.asList().flatten().associate { it.url to VideoState(it.watched, it.positionMs) }
            }
        }

    /**
     * Records that [video] starts playing, in the history unless it is disabled, and returns
     * where to resume it, in milliseconds: 0 for a video never started, last played to the end,
     * or when resuming is disabled.
     */
    suspend fun start(video: VideoItem): Long {
        val videoId = if (recordHistory()) history.record(video) else database.storeVideo(video)
        if (!resumePlayback()) return 0
        return stateDao.get(videoId)?.positionMs ?: 0
    }

    /**
     * Stores how far the video at [url] was played. Near the end ([isFinished]), the video is
     * marked watched and its position reset, so that it plays from the start next time.
     * Positions of live streams (unknown [durationMs]) and of the first seconds are not kept.
     */
    suspend fun savePosition(
        url: String,
        positionMs: Long,
        durationMs: Long,
    ) {
        if (durationMs <= 0) return
        val videoId = database.videoDao().getByUrl(url)?.id ?: return
        if (isFinished(positionMs, durationMs)) {
            database.withWriteTransaction {
                stateDao.setWatched(videoId, watched = true, now = now())
                stateDao.setPosition(videoId, positionMs = 0, now = now())
            }
        } else if (positionMs >= MIN_RESUME_POSITION_MS) {
            stateDao.setPosition(videoId, positionMs, now())
        }
    }

    companion object {
        /** Positions below this are not worth resuming. */
        const val MIN_RESUME_POSITION_MS = 5_000L

        /** A video is finished when less than this remains, or 95 % of it was played. */
        const val END_MARGIN_MS = 10_000L

        /** Well under SQLite's limit on bound parameters (999 before SQLite 3.32). */
        private const val MAX_URLS_PER_QUERY = 500

        fun isFinished(
            positionMs: Long,
            durationMs: Long,
        ): Boolean = positionMs >= durationMs - END_MARGIN_MS || positionMs * 100 >= durationMs * 95
    }
}
