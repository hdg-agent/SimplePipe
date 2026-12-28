package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey

/**
 * A video saved for offline playback, or waiting to be. The media files are outside the
 * database, in a folder named after [videoId]. Added in schema 4.
 */
@Entity(
    tableName = "downloads",
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class DownloadEntity(
    @PrimaryKey
    @ColumnInfo(name = "video_id")
    val videoId: Long,
    /** One of the `STATUS_` constants. */
    val status: String = STATUS_QUEUED,
    /** When the user asked for it, in epoch milliseconds. */
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    /** Bytes on disk; the exact size of the files once completed. */
    @ColumnInfo(name = "downloaded_bytes")
    val downloadedBytes: Long = 0,
    /** Size of the files to download, when known. */
    @ColumnInfo(name = "total_bytes")
    val totalBytes: Long? = null,
    /** Quality of the video ("720p"), when known. */
    val height: Int? = null,
    /** Why the download failed: a name chosen by `core:data`. */
    val error: String? = null,
    /** Language and format of the subtitle file, when one was saved. */
    @ColumnInfo(name = "subtitle_language")
    val subtitleLanguage: String? = null,
    @ColumnInfo(name = "subtitle_mime_type")
    val subtitleMimeType: String? = null,
) {
    companion object {
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_DOWNLOADING = "DOWNLOADING"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_FAILED = "FAILED"
    }
}

/** A download with its video and the user's state for it. */
data class DownloadedVideo(
    @Embedded
    val video: VideoEntity,
    val status: String,
    @ColumnInfo(name = "downloaded_bytes")
    val downloadedBytes: Long,
    @ColumnInfo(name = "total_bytes")
    val totalBytes: Long?,
    val height: Int?,
    val error: String?,
    val watched: Boolean,
    @ColumnInfo(name = "position_ms")
    val positionMs: Long,
)
