package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import com.hdg.simplepipe.core.database.model.UrlVideoState
import com.hdg.simplepipe.core.database.model.VideoStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class VideoStateDao {
    @Query("SELECT * FROM video_states WHERE video_id = :videoId")
    abstract fun observe(videoId: Long): Flow<VideoStateEntity?>

    @Query("SELECT * FROM video_states WHERE video_id = :videoId")
    abstract suspend fun get(videoId: Long): VideoStateEntity?

    @Query("SELECT * FROM video_states")
    abstract suspend fun getAll(): List<VideoStateEntity>

    /** States of the stored videos among [urls]; videos never watched nor started have none. */
    @Query(
        """
        SELECT v.url AS url, s.watched AS watched, s.position_ms AS position_ms
        FROM video_states s JOIN videos v ON v.id = s.video_id
        WHERE v.url IN (:urls) AND (s.watched OR s.position_ms > 0)
        """,
    )
    abstract fun observeByUrls(urls: List<String>): Flow<List<UrlVideoState>>

    @Upsert
    abstract suspend fun upsert(state: VideoStateEntity)

    @Upsert
    abstract suspend fun upsertAll(states: List<VideoStateEntity>)

    /** Marks a video watched or unwatched, keeping its resume position. */
    @Transaction
    open suspend fun setWatched(
        videoId: Long,
        watched: Boolean,
        now: Long,
    ) {
        val current = get(videoId)
        upsert(
            current?.copy(watched = watched, updatedAt = now)
                ?: VideoStateEntity(videoId = videoId, watched = watched, updatedAt = now),
        )
    }

    /** Stores the resume position, keeping the watched flag. */
    @Transaction
    open suspend fun setPosition(
        videoId: Long,
        positionMs: Long,
        now: Long,
    ) {
        val current = get(videoId)
        upsert(
            current?.copy(positionMs = positionMs, updatedAt = now)
                ?: VideoStateEntity(videoId = videoId, positionMs = positionMs, updatedAt = now),
        )
    }
}
