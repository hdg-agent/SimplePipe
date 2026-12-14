package com.hdg.simplepipe.core.data.model

/** Which feed videos to show according to their watched state. */
enum class WatchedFilter {
    ALL,
    UNWATCHED,
    WATCHED,
}

/**
 * @property groupId only subscriptions of this group, or all when null.
 * @property includeShorts whether YouTube Shorts are listed.
 */
data class FeedFilter(
    val groupId: Long? = null,
    val watched: WatchedFilter = WatchedFilter.UNWATCHED,
    val includeShorts: Boolean = true,
)

/** A video of the subscription feed, with the user's state for it. */
data class FeedEntry(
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

/** Progress of a running feed refresh. */
data class RefreshProgress(
    val done: Int,
    val total: Int,
)

/**
 * Outcome of a feed refresh.
 *
 * @property failures subscription id to a short reason, for the subscriptions that failed.
 */
data class RefreshReport(
    val refreshed: Int,
    val newVideos: Int,
    val failures: Map<Long, String>,
)
