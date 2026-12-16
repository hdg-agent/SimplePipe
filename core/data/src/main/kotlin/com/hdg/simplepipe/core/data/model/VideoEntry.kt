package com.hdg.simplepipe.core.data.model

/** A stored video with the user's state for it, as lists show it. */
data class VideoEntry(
    val videoId: Long,
    val url: String,
    val title: String,
    /** Null when unknown or live. */
    val durationSeconds: Long?,
    val uploaderName: String,
    val uploaderUrl: String?,
    val thumbnailUrl: String?,
    val viewCount: Long?,
    /** Epoch milliseconds. */
    val uploadDate: Long?,
    val isUploadDateApproximation: Boolean,
    val isShort: Boolean,
    val isLive: Boolean,
    val isMembersOnly: Boolean,
    val watched: Boolean,
    val positionMs: Long,
)

/** The user's state for a video: watched flag and resume position in milliseconds. */
data class VideoState(
    val watched: Boolean,
    val positionMs: Long,
)
