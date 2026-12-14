package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import com.hdg.simplepipe.core.database.model.VideoEntity

@Dao
abstract class VideoDao {
    @Query("SELECT * FROM videos WHERE id = :id")
    abstract suspend fun getById(id: Long): VideoEntity?

    @Query("SELECT * FROM videos WHERE url = :url")
    abstract suspend fun getByUrl(url: String): VideoEntity?

    @Query("SELECT * FROM videos")
    abstract suspend fun getAll(): List<VideoEntity>

    /** Videos with one of [urls]; callers keep lists under SQLite's variable limit. */
    @Query("SELECT * FROM videos WHERE url IN (:urls)")
    abstract suspend fun getByUrls(urls: List<String>): List<VideoEntity>

    /** Deletes a video together with its state, history entries and playlist items. */
    @Query("DELETE FROM videos WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insert(video: VideoEntity): Long

    @Update
    protected abstract suspend fun update(video: VideoEntity)

    /**
     * Inserts [video], or refreshes the stored video with the same URL, keeping its id so that
     * states, history and playlists stay attached. Returns the video id.
     */
    @Transaction
    open suspend fun upsertByUrl(video: VideoEntity): Long {
        val existing = getByUrl(video.url) ?: return insert(video.copy(id = 0))
        update(video.copy(id = existing.id))
        return existing.id
    }
}
