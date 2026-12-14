package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.hdg.simplepipe.core.database.model.HistoryVideo
import com.hdg.simplepipe.core.database.model.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY watched_at DESC")
    fun observeAll(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history ORDER BY watched_at DESC")
    suspend fun getAll(): List<WatchHistoryEntity>

    /** Watched videos, most recently watched first, one row per video. */
    @Query(
        """
        SELECT v.*, h.last_watched_at, h.watch_count,
            COALESCE(s.watched, 0) AS watched, COALESCE(s.position_ms, 0) AS position_ms
        FROM (
            SELECT video_id, MAX(watched_at) AS last_watched_at, SUM(repeat_count) AS watch_count
            FROM watch_history GROUP BY video_id
        ) h
        JOIN videos v ON v.id = h.video_id
        LEFT JOIN video_states s ON s.video_id = h.video_id
        ORDER BY h.last_watched_at DESC
        LIMIT :limit
        """,
    )
    fun observeVideos(limit: Int): Flow<List<HistoryVideo>>

    /** The most recent entry of the whole history. */
    @Query("SELECT * FROM watch_history ORDER BY watched_at DESC LIMIT 1")
    suspend fun getLatest(): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE video_id = :videoId AND watched_at = :watchedAt")
    suspend fun delete(
        videoId: Long,
        watchedAt: Long,
    )

    @Query("DELETE FROM watch_history WHERE video_id = :videoId")
    suspend fun deleteVideo(videoId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WatchHistoryEntity>)

    @Query("DELETE FROM watch_history")
    suspend fun clear()
}
