package com.hdg.simplepipe.core.data.model

/** A playlist stored on the device. */
data class LocalPlaylist(
    val id: Long,
    val name: String,
    val videoCount: Int,
    val thumbnailUrl: String?,
)

/** A video at [position] of a local playlist; a video may appear at several positions. */
data class PlaylistEntry(
    val position: Int,
    val video: VideoEntry,
)

/** A YouTube playlist the user bookmarked, as it was when last seen. */
data class BookmarkedPlaylist(
    val id: Long,
    val url: String,
    val name: String?,
    val thumbnailUrl: String?,
    val uploaderName: String?,
    val videoCount: Long?,
)

/** A video of the watch history. */
data class HistoryEntry(
    val video: VideoEntry,
    /** Epoch milliseconds. */
    val lastWatchedAt: Long,
    val watchCount: Long,
)
