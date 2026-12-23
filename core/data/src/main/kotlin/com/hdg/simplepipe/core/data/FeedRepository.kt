package com.hdg.simplepipe.core.data

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.data.model.FeedFilter
import com.hdg.simplepipe.core.data.model.RefreshProgress
import com.hdg.simplepipe.core.data.model.RefreshReport
import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.data.model.WatchedFilter
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.FeedItemEntity
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.SubscriptionRefreshEntity
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The subscription feed: what is stored locally, and how it is refreshed from YouTube. */
class FeedRepository(
    private val database: SimplePipeDatabase,
    private val youtube: YouTubeRepository,
    /** Read once per refresh, so that a settings change applies to the next one. */
    private val policy: suspend () -> FeedRefreshPolicy = { FeedRefreshPolicy() },
    /** Whether YouTube rate limited the app a moment ago; no refresh starts meanwhile. */
    private val isRateLimited: () -> Boolean = { false },
    private val now: () -> Long = System::currentTimeMillis,
    private val pause: suspend (Duration) -> Unit = { delay(it) },
    private val random: Random = Random.Default,
) {
    private val refreshMutex = Mutex()
    private val progress = MutableStateFlow<RefreshProgress?>(null)

    /** Progress of the running refresh, or null when none runs. */
    val refreshProgress: StateFlow<RefreshProgress?> = progress.asStateFlow()

    /** Feed videos matching [filter], most recent first, at most [limit]. */
    fun observeFeed(
        filter: FeedFilter,
        limit: Int,
    ): Flow<List<VideoEntry>> =
        database
            .feedDao()
            .observeFeed(
                groupId = filter.groupId,
                watched =
                    when (filter.watched) {
                        WatchedFilter.ALL -> null
                        WatchedFilter.UNWATCHED -> false
                        WatchedFilter.WATCHED -> true
                    },
                includeShorts = filter.includeShorts,
                limit = limit,
            ).map { videos -> videos.map { it.video.toEntry(it.watched, it.positionMs) } }

    fun observeUnwatchedCount(): Flow<Int> = database.feedDao().observeUnwatchedCount()

    suspend fun setWatched(
        videoId: Long,
        watched: Boolean,
    ) = database.videoStateDao().setWatched(videoId, watched, now())

    /**
     * Fetches new videos for the subscriptions of [groupId], or all, that were not refreshed in
     * the last [FeedRefreshPolicy.minRefreshInterval]. A refresh already running is waited for
     * rather than run twice in parallel.
     *
     * When YouTube rate limits the app, the refresh stops: the subscriptions not yet started are
     * left for a later run ([RefreshReport.skipped]), since more requests only prolong the block.
     * Nothing is requested while the app is still in the pause that follows a rate limit.
     *
     * It stops likewise after [FeedRefreshPolicy.maxNetworkFailures] connection failures in a
     * row ([RefreshReport.offline]).
     */
    suspend fun refresh(groupId: Long? = null): RefreshReport =
        refreshMutex.withLock {
            if (isRateLimited()) {
                return@withLock RefreshReport(refreshed = 0, newVideos = 0, failures = emptyMap(), rateLimited = true)
            }
            val policy = policy()
            val states = database.feedDao().getRefreshStates().associateBy { it.subscriptionId }
            val subscriptions = subscriptionsToRefresh(groupId, states, policy)
            progress.value = RefreshProgress(0, subscriptions.size)
            try {
                val run = Run(policy)
                val semaphore = Semaphore(policy.concurrency)
                val outcomes =
                    coroutineScope {
                        subscriptions
                            .map { subscription ->
                                async {
                                    semaphore.withPermit<Outcome?> {
                                        if (run.stopped) return@withPermit null
                                        run.pace()
                                        if (run.stopped) return@withPermit null
                                        refreshOne(subscription, states[subscription.id], run).also {
                                            progress.update { it?.copy(done = it.done + 1) }
                                        }
                                    }
                                }
                            }.awaitAll()
                    }
                database.feedDao().deleteOldFeedVideos(before = now() - policy.horizon.inWholeMilliseconds)
                val done = outcomes.filterNotNull()
                RefreshReport(
                    refreshed = done.count { it.error == null },
                    newVideos = done.sumOf { it.newVideos },
                    failures =
                        done
                            .mapNotNull { outcome ->
                                outcome.error?.let { outcome.subscriptionId to it }
                            }.toMap(),
                    skipped = outcomes.count { it == null },
                    rateLimited = run.rateLimited,
                    offline = run.offline || (done.isNotEmpty() && done.all { it.error == NETWORK_ERROR }),
                )
            } finally {
                progress.value = null
            }
        }

    /**
     * Least recently refreshed first, so that an interrupted refresh is continued next time.
     * Subscriptions refreshed, or tried, less than [FeedRefreshPolicy.minRefreshInterval] ago
     * are left out. A try that failed for lack of a connection does not count: YouTube never
     * saw it, and the user refreshes again as soon as the connection is back.
     */
    private suspend fun subscriptionsToRefresh(
        groupId: Long?,
        states: Map<Long, SubscriptionRefreshEntity>,
        policy: FeedRefreshPolicy,
    ): List<SubscriptionEntity> {
        val all = database.subscriptionDao().getAll()
        val selected =
            if (groupId == null) {
                all
            } else {
                val members =
                    database
                        .subscriptionGroupDao()
                        .getAllMembers()
                        .filter { it.groupId == groupId }
                        .mapTo(HashSet()) { it.subscriptionId }
                all.filter { it.id in members }
            }
        val recent = now() - policy.minRefreshInterval.inWholeMilliseconds
        return selected
            .filter { subscription -> states[subscription.id].lastAttempt() <= recent }
            .sortedBy { states[it.id]?.refreshedAt ?: Long.MIN_VALUE }
    }

    private fun SubscriptionRefreshEntity?.lastAttempt(): Long =
        maxOf(
            this?.refreshedAt ?: Long.MIN_VALUE,
            this?.errorAt?.takeIf { error != NETWORK_ERROR } ?: Long.MIN_VALUE,
        )

    private suspend fun refreshOne(
        subscription: SubscriptionEntity,
        state: SubscriptionRefreshEntity?,
        run: Run,
    ): Outcome {
        val policy = run.policy
        val timestamp = now()
        val lastFull = state?.fullRefreshedAt
        val full = run.takeFullRefresh(isFullRefreshDue(subscription.id, lastFull, timestamp, policy))
        return try {
            val videos =
                if (full) {
                    val channel = youtube.channel(subscription.url)
                    updateSubscription(subscription, channel)
                    fetchChannelVideos(channel, timestamp, policy)
                } else {
                    youtube.channelFeed(subscription.url)
                }
            val newVideos = store(subscription, videos)
            database.feedDao().upsertRefreshState(
                SubscriptionRefreshEntity(
                    subscriptionId = subscription.id,
                    refreshedAt = timestamp,
                    fullRefreshedAt = if (full) timestamp else lastFull,
                ),
            )
            run.onAnswer()
            Outcome(subscription.id, newVideos, error = null)
        } catch (exception: ExtractionException) {
            when (exception) {
                is ExtractionException.BlockedByYouTube -> run.onRateLimited()
                is ExtractionException.Network -> run.onNetworkFailure()
                else -> run.onAnswer()
            }
            val reason = if (exception is ExtractionException.Network) NETWORK_ERROR else exception.reason()
            database.feedDao().upsertRefreshState(
                (state ?: SubscriptionRefreshEntity(subscription.id)).copy(error = reason, errorAt = timestamp),
            )
            Outcome(subscription.id, newVideos = 0, error = reason)
        }
    }

    /**
     * Due once [FeedRefreshPolicy.fullRefreshInterval] plus this subscription's share of
     * [FeedRefreshPolicy.fullRefreshSpread] has passed since the last full refresh.
     */
    private fun isFullRefreshDue(
        subscriptionId: Long,
        lastFull: Long?,
        timestamp: Long,
        policy: FeedRefreshPolicy,
    ): Boolean {
        if (lastFull == null) return true
        val spread = policy.fullRefreshSpread.inWholeMilliseconds
        val offset = if (spread > 0) Random(subscriptionId).nextLong(spread) else 0L
        return timestamp - lastFull >= policy.fullRefreshInterval.inWholeMilliseconds + offset
    }

    /** State shared by the subscriptions of one refresh. */
    private inner class Run(
        val policy: FeedRefreshPolicy,
    ) {
        private val limited = AtomicBoolean(false)
        private val networkFailures = AtomicInteger(0)
        private val fullRefreshes = AtomicInteger(0)
        private val pacing = Mutex()
        private var started = 0

        /** Whether YouTube rate limited this run. */
        val rateLimited: Boolean get() = limited.get()

        /** Whether the connection seems lost; stays true once reached. */
        @Volatile
        var offline = false
            private set

        /** Whether the subscriptions not started yet are left for a later run. */
        val stopped: Boolean get() = rateLimited || offline

        fun onRateLimited() = limited.set(true)

        fun onNetworkFailure() {
            if (networkFailures.incrementAndGet() >= policy.maxNetworkFailures) offline = true
        }

        /** YouTube answered, be it with an error: the connection works. */
        fun onAnswer() = networkFailures.set(0)

        /** Whether this subscription gets the full refresh it is [due] for, within the cap. */
        fun takeFullRefresh(due: Boolean): Boolean =
            due && fullRefreshes.getAndIncrement() < policy.maxFullRefreshesPerRun

        /** Waits before the next subscription starts: one at a time, spaced, batch by batch. */
        suspend fun pace() {
            pacing.withLock {
                if (started > 0) {
                    val batchEnds = policy.batchSize > 0 && started % policy.batchSize == 0
                    pause(random.between(if (batchEnds) policy.batchPause else policy.spacing))
                }
                started++
            }
        }
    }

    /** Videos tab pages, newest first, until the horizon or [FeedRefreshPolicy.maxPages]. */
    private suspend fun fetchChannelVideos(
        channel: ChannelDetails,
        timestamp: Long,
        policy: FeedRefreshPolicy,
    ): List<VideoItem> {
        val oldest = timestamp - policy.horizon.inWholeMilliseconds
        val videos = mutableListOf<VideoItem>()
        var page = channel.videos
        var pages = 1
        while (true) {
            videos += page.items
            val next = page.next ?: break
            val reachedHorizon =
                page.items
                    .lastOrNull()
                    ?.uploadDate
                    ?.let { it.epochMillis < oldest } ?: false
            if (reachedHorizon || pages >= policy.maxPages) break
            page = youtube.nextPage(next)
            pages++
        }
        return videos.filter { video -> video.uploadDate?.let { it.epochMillis >= oldest } ?: true }
    }

    private suspend fun updateSubscription(
        subscription: SubscriptionEntity,
        channel: ChannelDetails,
    ) {
        val updated =
            subscription.copy(
                name = channel.name.ifBlank { subscription.name },
                avatarUrl = channel.avatarUrl ?: subscription.avatarUrl,
                description = channel.description ?: subscription.description,
                subscriberCount = channel.subscriberCount ?: subscription.subscriberCount,
            )
        if (updated != subscription) database.subscriptionDao().update(updated)
    }

    /** Stores [videos] for [subscription] and returns how many were new to the feed. */
    private suspend fun store(
        subscription: SubscriptionEntity,
        videos: List<VideoItem>,
    ): Int {
        if (videos.isEmpty()) return 0
        return database.withWriteTransaction {
            val videoDao = database.videoDao()
            val existing =
                videos
                    .map { it.url }
                    .chunked(SQLITE_VARIABLES_PER_QUERY)
                    .flatMap { videoDao.getByUrls(it) }
                    .associateBy { it.url }
            val ids =
                videos.map { video ->
                    videoDao.upsertByUrl(video.toEntity(subscription).mergedWith(existing[video.url]))
                }
            database.feedDao().insertItems(ids.map { FeedItemEntity(subscriptionId = subscription.id, videoId = it) })
            videos.count { it.url !in existing }
        }
    }

    private data class Outcome(
        val subscriptionId: Long,
        val newVideos: Int,
        val error: String?,
    )

    private companion object {
        const val SQLITE_VARIABLES_PER_QUERY = 500

        /** [SubscriptionRefreshEntity.error] of [ExtractionException.Network], read back by later refreshes. */
        const val NETWORK_ERROR = "Network"

        fun ExtractionException.reason(): String = this::class.simpleName ?: "Error"

        fun Random.between(range: ClosedRange<Duration>): Duration {
            val start = range.start.inWholeMilliseconds
            val end = range.endInclusive.inWholeMilliseconds
            return (if (end > start) nextLong(start, end + 1) else start).milliseconds
        }
    }
}
