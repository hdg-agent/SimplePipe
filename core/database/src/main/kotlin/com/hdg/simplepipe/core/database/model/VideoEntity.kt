package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A YouTube video (or live stream) known locally: seen in the feed, played, or added to a
 * playlist. Other tables reference it by [id].
 */
@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["url"], unique = true),
        Index(value = ["uploader_url", "upload_date"]),
        // Added in schema 3: the feed is read in this order.
        Index(value = ["upload_date"]),
    ],
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Canonical video URL, as returned by NewPipe Extractor. */
    val url: String,
    val title: String,
    /** NewPipe Extractor `StreamType` name, for example `VIDEO_STREAM` or `LIVE_STREAM`. */
    @ColumnInfo(name = "stream_type")
    val streamType: String,
    /** Duration in seconds; 0 when unknown or live. */
    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Long,
    @ColumnInfo(name = "uploader_name")
    val uploaderName: String,
    @ColumnInfo(name = "uploader_url")
    val uploaderUrl: String? = null,
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String? = null,
    @ColumnInfo(name = "view_count")
    val viewCount: Long? = null,
    /** Epoch milliseconds, when known. */
    @ColumnInfo(name = "upload_date")
    val uploadDate: Long? = null,
    /** Whether [uploadDate] was estimated from a relative date ("3 days ago"). */
    @ColumnInfo(name = "is_upload_date_approximation")
    val isUploadDateApproximation: Boolean? = null,
    /** Upload date as displayed by YouTube, kept when no exact date is available. */
    @ColumnInfo(name = "textual_upload_date")
    val textualUploadDate: String? = null,
    /** Vertical short video (YouTube Shorts). Added in schema 2. */
    @ColumnInfo(name = "is_short", defaultValue = "0")
    val isShort: Boolean = false,
    /** Who can watch it: one of the `AVAILABILITY_` constants. Added in schema 2. */
    @ColumnInfo(name = "availability", defaultValue = "'$AVAILABILITY_PUBLIC'")
    val availability: String = AVAILABILITY_PUBLIC,
) {
    companion object {
        const val AVAILABILITY_PUBLIC = "PUBLIC"
        const val AVAILABILITY_MEMBERS_ONLY = "MEMBERS_ONLY"
        const val AVAILABILITY_PAID = "PAID"
        const val AVAILABILITY_UPCOMING = "UPCOMING"
    }
}
