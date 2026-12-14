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
