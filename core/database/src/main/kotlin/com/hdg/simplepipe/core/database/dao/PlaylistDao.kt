package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import com.hdg.simplepipe.core.database.model.PlaylistEntity
import com.hdg.simplepipe.core.database.model.PlaylistItemEntity
import com.hdg.simplepipe.core.database.model.RemotePlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY display_index ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY display_index ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<PlaylistEntity>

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

    @Query("DELETE FROM remote_playlists WHERE id = :id")
    suspend fun delete(id: Long)
}
