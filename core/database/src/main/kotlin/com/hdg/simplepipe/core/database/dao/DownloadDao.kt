package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.hdg.simplepipe.core.database.model.DownloadEntity
import com.hdg.simplepipe.core.database.model.DownloadedVideo
import com.hdg.simplepipe.core.database.model.VideoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    /** Every download, most recently asked for first. */
    @Query(
        """
        SELECT v.*, d.status, d.downloaded_bytes, d.total_bytes, d.height, d.error,
            COALESCE(s.watched, 0) AS watched, COALESCE(s.position_ms, 0) AS position_ms
        FROM downloads d
        JOIN videos v ON v.id = d.video_id
        LEFT JOIN video_states s ON s.video_id = d.video_id
        ORDER BY d.created_at DESC, d.video_id DESC
        """,
    )
    fun observeVideos(): Flow<List<DownloadedVideo>>

    /** The status of the video at [url], or null when it was never downloaded. */
    @Query("SELECT d.status FROM downloads d JOIN videos v ON v.id = d.video_id WHERE v.url = :url")
    fun observeStatus(url: String): Flow<String?>

    /** Bytes on disk, unfinished downloads included. */
    @Query("SELECT COALESCE(SUM(downloaded_bytes), 0) FROM downloads")
    fun observeTotalBytes(): Flow<Long>

    @Query("SELECT d.* FROM downloads d JOIN videos v ON v.id = d.video_id WHERE v.url = :url")
    suspend fun getByUrl(url: String): DownloadEntity?

    /** The video to download now: an interrupted download first, then the oldest request. */
    @Query(
        """
        SELECT v.* FROM downloads d JOIN videos v ON v.id = d.video_id
        WHERE d.status IN ('QUEUED', 'DOWNLOADING')
        ORDER BY d.status = 'DOWNLOADING' DESC, d.created_at, d.video_id
        LIMIT 1
        """,
    )
    suspend fun getNext(): VideoEntity?

    @Query("SELECT video_id FROM downloads")
    suspend fun getVideoIds(): List<Long>

    /** Adds a download, unless the video already has one. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(download: DownloadEntity)

    @Query("UPDATE downloads SET status = 'QUEUED', error = NULL WHERE video_id = :videoId AND status = 'FAILED'")
    suspend fun requeueFailed(videoId: Long)

    /** Returns 0 when the download was deleted meanwhile, like the other updates. */
    @Query(
        """
        UPDATE downloads SET status = 'DOWNLOADING', error = NULL, downloaded_bytes = :downloadedBytes,
            total_bytes = :totalBytes, height = :height
        WHERE video_id = :videoId
        """,
    )
    suspend fun setProgress(
        videoId: Long,
        downloadedBytes: Long,
        totalBytes: Long?,
        height: Int?,
    ): Int

    @Query(
        """
        UPDATE downloads SET status = 'COMPLETED', error = NULL, downloaded_bytes = :bytes, total_bytes = :bytes,
            subtitle_language = :subtitleLanguage, subtitle_mime_type = :subtitleMimeType
        WHERE video_id = :videoId
        """,
    )
    suspend fun complete(
        videoId: Long,
        bytes: Long,
        subtitleLanguage: String?,
        subtitleMimeType: String?,
    ): Int

    @Query("UPDATE downloads SET status = 'FAILED', error = :error WHERE video_id = :videoId")
    suspend fun fail(
        videoId: Long,
        error: String,
    ): Int

    @Query("DELETE FROM downloads WHERE video_id = :videoId")
    suspend fun delete(videoId: Long)
}
