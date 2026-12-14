package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index

/** One entry of the watch history: a video opened at [watchedAt], [repeatCount] times in a row. */
@Entity(
    tableName = "watch_history",
    primaryKeys = ["video_id", "watched_at"],
    indices = [Index(value = ["watched_at"])],
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class WatchHistoryEntity(
    @ColumnInfo(name = "video_id")
    val videoId: Long,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "watched_at")
    val watchedAt: Long,
    @ColumnInfo(name = "repeat_count")
    val repeatCount: Long = 1,
)
