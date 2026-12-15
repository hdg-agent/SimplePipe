package com.hdg.simplepipe.core.data

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.data.model.HistoryEntry
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.WatchHistoryEntity
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The watch history, one entry per video, most recently watched first. */
class HistoryRepository(
    private val database: SimplePipeDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao = database.watchHistoryDao()

    fun observeHistory(limit: Int): Flow<List<HistoryEntry>> =
        dao.observeVideos(limit).map { videos ->
            videos.map { HistoryEntry(it.video.toEntry(it.watched, it.positionMs), it.lastWatchedAt, it.watchCount) }
        }

    /**
     * Records that [video] starts playing. Playing the same video again right after counts as a
     * repeat of the latest entry, as in NewPipe, so that the history keeps one row per session.
     * Returns the stored video's id.
     */
    suspend fun record(video: VideoItem): Long =
        database.withWriteTransaction {
            val videoId = database.storeVideo(video)
            val latest = dao.getLatest()
            if (latest != null && latest.videoId == videoId) {
                dao.delete(latest.videoId, latest.watchedAt)
                dao.insert(latest.copy(watchedAt = now(), repeatCount = latest.repeatCount + 1))
            } else {
                dao.insert(WatchHistoryEntity(videoId = videoId, watchedAt = now()))
            }
            videoId
        }

    /** Removes every entry of the video; its watched state and position are kept. */
    suspend fun remove(videoId: Long) = dao.deleteVideo(videoId)

    suspend fun clear() = dao.clear()
}
