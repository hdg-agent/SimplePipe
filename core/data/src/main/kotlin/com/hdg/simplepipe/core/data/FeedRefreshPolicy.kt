package com.hdg.simplepipe.core.data

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * How deep and how often the feed is fetched.
 *
 * A subscription gets a full refresh (its Videos tab, page by page, back to [horizon]) when it
 * never had one or the last one is older than [fullRefreshInterval]; otherwise a quick refresh
 * reads its RSS feed (15 latest uploads, one light request).
 *
 * @property horizon how far back the feed goes; older feed videos are pruned unless the user
 *   has a state, history or playlist entry for them.
 * @property maxPages upper bound of Videos tab pages per full refresh.
 * @property concurrency subscriptions fetched in parallel.
 */
data class FeedRefreshPolicy(
    val horizon: Duration = 180.days,
    val fullRefreshInterval: Duration = 7.days,
    val maxPages: Int = 10,
    val concurrency: Int = 4,
)
