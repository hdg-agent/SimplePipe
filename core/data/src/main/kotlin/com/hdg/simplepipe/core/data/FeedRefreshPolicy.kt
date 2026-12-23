package com.hdg.simplepipe.core.data

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * How deep, how often and how fast the feed is fetched.
 *
 * A subscription gets a full refresh (its Videos tab, page by page, back to [horizon]) when it
 * never had one or the last one is older than [fullRefreshInterval]; otherwise a quick refresh
 * reads its RSS feed (15 latest uploads, one light request).
 *
 * The pace keeps YouTube from rate limiting the app (HTTP 429, ADR 0017): requests are spaced,
 * full refreshes are spread over time and capped per run, and subscriptions refreshed a moment
 * ago are skipped.
 *
 * @property horizon how far back the feed goes; older feed videos are pruned unless the user
 *   has a state, history or playlist entry for them.
 * @property fullRefreshInterval minimum time between two full refreshes of a subscription.
 * @property fullRefreshSpread extra time, from zero to this, added to [fullRefreshInterval] for
 *   each subscription (fixed per subscription), so that subscriptions imported together do not
 *   all need a full refresh on the same day.
 * @property maxFullRefreshesPerRun full refreshes per run at most; the other subscriptions due
 *   for one get a quick refresh and wait for a later run.
 * @property maxPages upper bound of Videos tab pages per full refresh.
 * @property minRefreshInterval subscriptions refreshed more recently than this are skipped.
 * @property maxNetworkFailures connection failures in a row after which the refresh stops: the
 *   device is most likely offline, and the other subscriptions would fail one by one.
 * @property concurrency subscriptions fetched in parallel.
 * @property spacing pause range between the starts of two subscriptions' refreshes.
 * @property batchSize every that many subscriptions, the refresh pauses for [batchPause].
 * @property batchPause pause range between batches.
 */
data class FeedRefreshPolicy(
    val horizon: Duration = 180.days,
    val fullRefreshInterval: Duration = 7.days,
    val fullRefreshSpread: Duration = 3.days,
    val maxFullRefreshesPerRun: Int = 20,
    val maxPages: Int = 10,
    val minRefreshInterval: Duration = 15.minutes,
    val maxNetworkFailures: Int = 3,
    val concurrency: Int = 3,
    val spacing: ClosedRange<Duration> = 150.milliseconds..450.milliseconds,
    val batchSize: Int = 50,
    val batchPause: ClosedRange<Duration> = 6.seconds..12.seconds,
)
