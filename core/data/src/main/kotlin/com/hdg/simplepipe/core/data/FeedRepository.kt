package com.hdg.simplepipe.core.data

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.data.model.FeedEntry
import com.hdg.simplepipe.core.data.model.FeedFilter
import com.hdg.simplepipe.core.data.model.RefreshProgress
import com.hdg.simplepipe.core.data.model.RefreshReport
import com.hdg.simplepipe.core.data.model.WatchedFilter
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.FeedItemEntity
import com.hdg.simplepipe.core.database.model.FeedVideo
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.SubscriptionRefreshEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

/** The subscription feed: what is stored locally, and how it is refreshed from YouTube. */
class FeedRepository(
    private val database: SimplePipeDatabase,
    private val youtube: YouTubeRepository,
    private val policy: FeedRefreshPolicy = FeedRefreshPolicy(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val refreshMutex = Mutex()
    private val progress = MutableStateFlow<RefreshProgress?>(null)

    /** Progress of the running refresh, or null when none runs. */
    val refreshProgress: StateFlow<RefreshProgress?> = progress.asStateFlow()

    /** Feed videos matching [filter], most recent first, at most [limit]. */
    fun observeFeed(
        filter: FeedFilter,
        limit: Int,
    ): Flow<List<FeedEntry>> =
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
            ).map { videos -> videos.map { it.toEntry() } }

    fun observeUnwatchedCount(): Flow<Int> = database.feedDao().observeUnwatchedCount()

    suspend fun setWatched(
        videoId: Long,
        watched: Boolean,
    ) = database.videoStateDao().setWatched(videoId, watched, now())

    /**
     * Fetches new videos for every subscription, or for those of [groupId]. A refresh already
     * running is waited for rather than run twice in parallel.
     */
    suspend fun refresh(groupId: Long? = null): RefreshReport =
        refreshMutex.withLock {
            val states = database.feedDao().getRefreshStates().associateBy { it.subscriptionId }
            val subscriptions = subscriptionsToRefresh(groupId, states)
            progress.value = RefreshProgress(0, subscriptions.size)
            try {
                val semaphore = Semaphore(policy.concurrency)
                val outcomes =
                    coroutineScope {
                        subscriptions
                            .map { subscription ->
                                async {
                                    semaphore.withPermit {
                                        refreshOne(subscription, states[subscription.id]).also {
                                            progress.update { it?.copy(done = it.done + 1) }
                                        }
                                    }
                                }
                            }.awaitAll()
                    }
                database.feedDao().deleteOldFeedVideos(before = now() - policy.horizon.inWholeMilliseconds)
                RefreshReport(
                    refreshed = outcomes.count { it.error == null },
                    newVideos = outcomes.sumOf { it.newVideos },
                    failures =
                        outcomes
                            .mapNotNull { outcome ->
                                outcome.error?.let { outcome.subscriptionId to it }
                            }.toMap(),
                )
            } finally {
                progress.value = null
            }
        }

    /** Least recently refreshed first, so that an interrupted refresh is continued next time. */
    private suspend fun subscriptionsToRefresh(
        groupId: Long?,
        states: Map<Long, SubscriptionRefreshEntity>,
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
        return selected.sortedBy { states[it.id]?.refreshedAt ?: Long.MIN_VALUE }
    }

    private suspend fun refreshOne(
        subscription: SubscriptionEntity,
        state: SubscriptionRefreshEntity?,
    ): Outcome {
        val timestamp = now()
        val lastFull = state?.fullRefreshedAt
        val full = lastFull == null || timestamp - lastFull >= policy.fullRefreshInterval.inWholeMilliseconds
        return try {
            val videos =
                if (full) {
                    val channel = youtube.channel(subscription.url)
                    updateSubscription(subscription, channel)
                    fetchChannelVideos(channel, timestamp)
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
            Outcome(subscription.id, newVideos, error = null)
        } catch (exception: ExtractionException) {
            val reason = exception::class.simpleName ?: "Error"
            database.feedDao().upsertRefreshState(
                (state ?: SubscriptionRefreshEntity(subscription.id)).copy(error = reason, errorAt = timestamp),
            )
            Outcome(subscription.id, newVideos = 0, error = reason)
        }
    }

    /** Videos tab pages, newest first, until the horizon or [FeedRefreshPolicy.maxPages]. */
    private suspend fun fetchChannelVideos(
        channel: ChannelDetails,
        timestamp: Long,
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
    }
}

/** Builds the stored video, attributing it to [subscription] when YouTube gave no uploader. */
internal fun VideoItem.toEntity(subscription: SubscriptionEntity): VideoEntity =
    VideoEntity(
        url = url,
        title = title,
        streamType = type.newPipeName,
        durationSeconds = durationSeconds ?: 0,
        uploaderName = uploaderName ?: subscription.name,
        uploaderUrl = uploaderUrl ?: subscription.url,
        thumbnailUrl = thumbnailUrl,
        viewCount = viewCount,
        uploadDate = uploadDate?.epochMillis,
        isUploadDateApproximation = uploadDate?.isApproximation,
        textualUploadDate = uploadDate?.text,
        isShort = isShort,
        availability =
            when (availability) {
                Availability.PUBLIC -> VideoEntity.AVAILABILITY_PUBLIC
                Availability.MEMBERS_ONLY -> VideoEntity.AVAILABILITY_MEMBERS_ONLY
                Availability.PAID -> VideoEntity.AVAILABILITY_PAID
                Availability.UPCOMING -> VideoEntity.AVAILABILITY_UPCOMING
            },
    )

/**
 * Keeps what [existing] knows better: RSS feeds have no duration and the Videos tab only gives
 * approximate dates ("3 weeks ago"), so a known duration and an exact date are never replaced.
 */
internal fun VideoEntity.mergedWith(existing: VideoEntity?): VideoEntity {
    if (existing == null) return this
    val keepExistingDate =
        existing.uploadDate != null && existing.isUploadDateApproximation == false && isUploadDateApproximation != false
    return copy(
        id = existing.id,
        durationSeconds = if (durationSeconds > 0) durationSeconds else existing.durationSeconds,
        thumbnailUrl = thumbnailUrl ?: existing.thumbnailUrl,
        viewCount = viewCount ?: existing.viewCount,
        uploadDate = if (keepExistingDate) existing.uploadDate else uploadDate ?: existing.uploadDate,
        isUploadDateApproximation =
            if (keepExistingDate) {
                existing.isUploadDateApproximation
            } else {
                isUploadDateApproximation
                    ?: existing.isUploadDateApproximation
            },
        textualUploadDate = textualUploadDate ?: existing.textualUploadDate,
        isShort = isShort || existing.isShort,
    )
}

private fun FeedVideo.toEntry(): FeedEntry =
    FeedEntry(
        videoId = video.id,
        url = video.url,
        title = video.title,
        durationSeconds = video.durationSeconds.takeIf { it > 0 },
        uploaderName = video.uploaderName,
        uploaderUrl = video.uploaderUrl,
        thumbnailUrl = video.thumbnailUrl,
        viewCount = video.viewCount,
        uploadDate = video.uploadDate,
        isUploadDateApproximation = video.isUploadDateApproximation ?: false,
        isShort = video.isShort,
        isLive = video.streamType == VideoType.LIVE.newPipeName,
        isMembersOnly = video.availability == VideoEntity.AVAILABILITY_MEMBERS_ONLY,
        watched = watched,
        positionMs = positionMs,
    )
