package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey

/**
 * Per-video user state: explicit watched flag and resume position.
 *
 * Watched is a first-class state, independent of the position: a video can be marked watched
 * without being played, and unmarked without losing its position.
 */
@Entity(
    tableName = "video_states",
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class VideoStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "video_id")
    val videoId: Long,
    val watched: Boolean = false,
    /** Resume position in milliseconds. */
    @ColumnInfo(name = "position_ms")
    val positionMs: Long = 0,
    /** Epoch milliseconds of the last change. */
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
