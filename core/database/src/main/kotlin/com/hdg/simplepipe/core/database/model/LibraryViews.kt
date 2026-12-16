package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Embedded

/** A local playlist with what its list row shows. */
data class PlaylistSummary(
    val id: Long,
    val name: String,
    @ColumnInfo(name = "item_count")
    val itemCount: Int,
    /** The chosen thumbnail, else the first item's; null for an empty playlist. */
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String?,
)

/** A video at [position] of a local playlist, with the user's state for it. */
data class PlaylistVideo(
    val position: Int,
    @Embedded
    val video: VideoEntity,
    val watched: Boolean,
    @ColumnInfo(name = "position_ms")
    val positionMs: Long,
)

/** A video of the watch history: when it was last watched and how many times in total. */
data class HistoryVideo(
    @Embedded
    val video: VideoEntity,
    @ColumnInfo(name = "last_watched_at")
    val lastWatchedAt: Long,
    @ColumnInfo(name = "watch_count")
    val watchCount: Long,
    val watched: Boolean,
    @ColumnInfo(name = "position_ms")
    val positionMs: Long,
)

/** The user's state for the video at [url], for lists of videos that come from YouTube. */
data class UrlVideoState(
    val url: String,
    val watched: Boolean,
    @ColumnInfo(name = "position_ms")
    val positionMs: Long,
)
