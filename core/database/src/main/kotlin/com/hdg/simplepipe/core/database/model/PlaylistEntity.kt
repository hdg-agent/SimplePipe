package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** A playlist stored on the device. */
@Entity(
    tableName = "playlists",
    indices = [Index(value = ["thumbnail_video_id"])],
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["thumbnail_video_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    /** Video whose thumbnail represents the playlist; `null` for the first item's. */
    @ColumnInfo(name = "thumbnail_video_id")
    val thumbnailVideoId: Long? = null,
    /** Whether the user chose the thumbnail, so it does not follow the first item. */
    @ColumnInfo(name = "is_thumbnail_permanent")
    val isThumbnailPermanent: Boolean = false,
    /** Manual ordering among playlists; -1 when never reordered. */
    @ColumnInfo(name = "display_index")
    val displayIndex: Long = -1,
)

/** A video at a [position] of a local playlist. A video may appear several times. */
@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlist_id", "position"],
    indices = [Index(value = ["video_id"])],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlist_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PlaylistItemEntity(
    @ColumnInfo(name = "playlist_id")
    val playlistId: Long,
    val position: Int,
    @ColumnInfo(name = "video_id")
    val videoId: Long,
)

/** A YouTube playlist bookmarked by the user. */
@Entity(
    tableName = "remote_playlists",
    indices = [Index(value = ["url"], unique = true)],
)
data class RemotePlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val name: String? = null,
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String? = null,
    val uploader: String? = null,
    @ColumnInfo(name = "stream_count")
    val streamCount: Long? = null,
    @ColumnInfo(name = "display_index")
    val displayIndex: Long = -1,
)
