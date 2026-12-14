package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Embedded

/** A feed video with the user's state for it. */
data class FeedVideo(
    @Embedded
    val video: VideoEntity,
    val watched: Boolean,
    @ColumnInfo(name = "position_ms")
    val positionMs: Long,
)
