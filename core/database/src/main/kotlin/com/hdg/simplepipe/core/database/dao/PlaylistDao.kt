package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import com.hdg.simplepipe.core.database.model.PlaylistEntity
import com.hdg.simplepipe.core.database.model.PlaylistItemEntity
import com.hdg.simplepipe.core.database.model.PlaylistSummary
import com.hdg.simplepipe.core.database.model.PlaylistVideo
import com.hdg.simplepipe.core.database.model.RemotePlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY display_index ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY display_index ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<PlaylistEntity>

    @Query(
        """
        SELECT p.id, p.name,
            (SELECT COUNT(*) FROM playlist_items i WHERE i.playlist_id = p.id) AS item_count,
            COALESCE(
                CASE WHEN p.is_thumbnail_permanent
                    THEN (SELECT v.thumbnail_url FROM videos v WHERE v.id = p.thumbnail_video_id)
                END,
                (
                    SELECT v.thumbnail_url FROM playlist_items i
                    JOIN videos v ON v.id = i.video_id
                    WHERE i.playlist_id = p.id
                    ORDER BY i.position ASC LIMIT 1
                )
            ) AS thumbnail_url
        FROM playlists p
        ORDER BY p.display_index ASC, p.name COLLATE NOCASE ASC
        """,
    )
    fun observeSummaries(): Flow<List<PlaylistSummary>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun observe(id: Long): Flow<PlaylistEntity?>

    @Query(
        """
        SELECT i.position, v.*, COALESCE(s.watched, 0) AS watched, COALESCE(s.position_ms, 0) AS position_ms
        FROM playlist_items i
        JOIN videos v ON v.id = i.video_id
        LEFT JOIN video_states s ON s.video_id = i.video_id
        WHERE i.playlist_id = :playlistId
        ORDER BY i.position ASC
        """,
    )
    fun observeVideos(playlistId: Long): Flow<List<PlaylistVideo>>

    /** Playlists that already hold the video at [videoUrl], to show them checked in "Add to playlist". */
    @Query(
        """
        SELECT DISTINCT i.playlist_id FROM playlist_items i
        JOIN videos v ON v.id = i.video_id
        WHERE v.url = :videoUrl
        """,
    )
    fun observePlaylistsContaining(videoUrl: String): Flow<List<Long>>

    @Query("SELECT MAX(position) FROM playlist_items WHERE playlist_id = :playlistId")
    suspend fun getLastPosition(playlistId: Long): Int?

    @Query("SELECT video_id FROM playlist_items WHERE playlist_id = :playlistId ORDER BY position ASC")
    suspend fun getVideoIds(playlistId: Long): List<Long>

    @Query("DELETE FROM playlist_items WHERE playlist_id = :playlistId")
    suspend fun deleteItems(playlistId: Long)

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun rename(
        id: Long,
        name: String,
    )

    @Insert
    suspend fun insert(playlist: PlaylistEntity): Long

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM playlist_items WHERE playlist_id = :playlistId ORDER BY position ASC")
    suspend fun getItems(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT * FROM playlist_items ORDER BY playlist_id ASC, position ASC")
    suspend fun getAllItems(): List<PlaylistItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<PlaylistItemEntity>)
}

@Dao
interface RemotePlaylistDao {
    @Query("SELECT * FROM remote_playlists ORDER BY display_index ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<RemotePlaylistEntity>>

    @Query("SELECT * FROM remote_playlists ORDER BY display_index ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<RemotePlaylistEntity>

    /** Returns the new id, or -1 when the URL is already bookmarked. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(playlist: RemotePlaylistEntity): Long

    @Query("SELECT * FROM remote_playlists WHERE id = :id")
    fun observe(id: Long): Flow<RemotePlaylistEntity?>

    @Query("SELECT * FROM remote_playlists WHERE url = :url")
    fun observeByUrl(url: String): Flow<RemotePlaylistEntity?>

    /** Refreshes the name, thumbnail, uploader and count of the bookmark with the same URL. */
    @Query(
        """
        UPDATE remote_playlists
        SET name = :name, thumbnail_url = :thumbnailUrl, uploader = :uploader, stream_count = :streamCount
        WHERE url = :url
        """,
    )
    suspend fun updateDetails(
        url: String,
        name: String?,
        thumbnailUrl: String?,
        uploader: String?,
        streamCount: Long?,
    )

    @Query("DELETE FROM remote_playlists WHERE id = :id")
    suspend fun delete(id: Long)
}
