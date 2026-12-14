package com.hdg.simplepipe.core.data

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.data.model.BookmarkedPlaylist
import com.hdg.simplepipe.core.data.model.LocalPlaylist
import com.hdg.simplepipe.core.data.model.PlaylistEntry
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.PlaylistEntity
import com.hdg.simplepipe.core.database.model.PlaylistItemEntity
import com.hdg.simplepipe.core.database.model.RemotePlaylistEntity
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Local playlists, and YouTube playlists bookmarked by the user. */
class PlaylistRepository(
    private val database: SimplePipeDatabase,
) {
    private val playlistDao = database.playlistDao()
    private val remoteDao = database.remotePlaylistDao()

    fun observePlaylists(): Flow<List<LocalPlaylist>> =
        playlistDao.observeSummaries().map { playlists ->
            playlists.map { LocalPlaylist(it.id, it.name, it.itemCount, it.thumbnailUrl) }
        }

    /** The playlist's name, or null once it is deleted. */
    fun observeName(id: Long): Flow<String?> = playlistDao.observe(id).map { it?.name }

    fun observeEntries(id: Long): Flow<List<PlaylistEntry>> =
        playlistDao.observeVideos(id).map { videos ->
            videos.map { PlaylistEntry(it.position, it.video.toEntry(it.watched, it.positionMs)) }
        }

    /** Ids of the playlists that hold the video at [videoUrl]. */
    fun observePlaylistsContaining(videoUrl: String): Flow<Set<Long>> =
        playlistDao.observePlaylistsContaining(videoUrl).map { it.toSet() }

    /** Creates a playlist, optionally with a first video, and returns its id. */
    suspend fun create(
        name: String,
        firstVideo: VideoItem? = null,
    ): Long =
        database.withWriteTransaction {
            val id = playlistDao.insert(PlaylistEntity(name = name.trim()))
            if (firstVideo != null) append(id, firstVideo)
            id
        }

    suspend fun rename(
        id: Long,
        name: String,
    ) = playlistDao.rename(id, name.trim())

    suspend fun delete(id: Long) = playlistDao.delete(id)

    /** Adds [video] at the end of the playlist. */
    suspend fun add(
        playlistId: Long,
        video: VideoItem,
    ) {
        database.withWriteTransaction { append(playlistId, video) }
    }

    suspend fun removeAt(
        playlistId: Long,
        position: Int,
    ) = rewrite(playlistId) { videoIds -> videoIds.apply { if (position in indices) removeAt(position) } }

    /** Moves the video at [from] to [to], shifting the videos in between. */
    suspend fun move(
        playlistId: Long,
        from: Int,
        to: Int,
    ) = rewrite(playlistId) { videoIds ->
        videoIds.apply {
            if (from in indices && to in indices) add(to, removeAt(from))
        }
    }

    fun observeBookmarks(): Flow<List<BookmarkedPlaylist>> =
        remoteDao.observeAll().map { playlists -> playlists.map { it.toBookmark() } }

    /** The bookmark of the playlist at [url], or null when it is not bookmarked. */
    fun observeBookmark(url: String): Flow<BookmarkedPlaylist?> = remoteDao.observeByUrl(url).map { it?.toBookmark() }

    /** Bookmarks [playlist], or refreshes its stored details if it is already bookmarked. */
    suspend fun bookmark(playlist: PlaylistDetails) {
        database.withWriteTransaction {
            val inserted =
                remoteDao.insert(
                    RemotePlaylistEntity(
                        url = playlist.url,
                        name = playlist.name,
                        thumbnailUrl = playlist.thumbnailUrl,
                        uploader = playlist.uploaderName,
                        streamCount = playlist.videoCount,
                    ),
                )
            if (inserted == -1L) refreshBookmark(playlist)
        }
    }

    /** Updates a bookmark with what YouTube shows now; does nothing if it is not bookmarked. */
    suspend fun refreshBookmark(playlist: PlaylistDetails) =
        remoteDao.updateDetails(
            url = playlist.url,
            name = playlist.name,
            thumbnailUrl = playlist.thumbnailUrl,
            uploader = playlist.uploaderName,
            streamCount = playlist.videoCount,
        )

    suspend fun removeBookmark(id: Long) = remoteDao.delete(id)

    private suspend fun append(
        playlistId: Long,
        video: VideoItem,
    ) {
        val videoId = database.storeVideo(video)
        val position = (playlistDao.getLastPosition(playlistId) ?: -1) + 1
        playlistDao.insertItems(listOf(PlaylistItemEntity(playlistId, position, videoId)))
    }

    /**
     * Rewrites the items of a playlist in the order [change] returns. Positions are a primary key,
     * so renumbering in place could collide; playlists are small enough to rewrite whole.
     */
    private suspend fun rewrite(
        playlistId: Long,
        change: (MutableList<Long>) -> List<Long>,
    ) {
        database.withWriteTransaction {
            val videoIds = change(playlistDao.getVideoIds(playlistId).toMutableList())
            playlistDao.deleteItems(playlistId)
            playlistDao.insertItems(
                videoIds.mapIndexed {
                    position,
                    videoId,
                    ->
                    PlaylistItemEntity(playlistId, position, videoId)
                },
            )
        }
    }

    private fun RemotePlaylistEntity.toBookmark() =
        BookmarkedPlaylist(
            id = id,
            url = url,
            name = name,
            thumbnailUrl = thumbnailUrl,
            uploaderName = uploader,
            videoCount = streamCount,
        )
}
