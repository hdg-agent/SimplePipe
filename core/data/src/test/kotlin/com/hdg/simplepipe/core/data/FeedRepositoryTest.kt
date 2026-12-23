package com.hdg.simplepipe.core.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.FakeYouTubeRepository.Companion.video
import com.hdg.simplepipe.core.data.model.FeedFilter
import com.hdg.simplepipe.core.data.model.WatchedFilter
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.SubscriptionRefreshEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class FeedRepositoryTest {
    private var now = 1_000L * DAY
    private val database =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SimplePipeDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val youtube = FakeYouTubeRepository()
    private val policy =
        FeedRefreshPolicy(
            horizon = 30.days,
            fullRefreshInterval = 7.days,
            fullRefreshSpread = Duration.ZERO,
            maxPages = 3,
            minRefreshInterval = Duration.ZERO,
            concurrency = 2,
            spacing = NO_PAUSE,
            batchPause = NO_PAUSE,
        )
    private val pauses = mutableListOf<Duration>()
    private var rateLimited = false

    private fun feedRepository(policy: FeedRefreshPolicy = this.policy) =
        FeedRepository(
            database,
            youtube,
            { policy },
            isRateLimited = { rateLimited },
            now = { now },
            pause = { if (it > Duration.ZERO) pauses += it },
        )

    private val feed = feedRepository()

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun firstRefreshReadsTheVideosTabBackToTheHorizon() =
        runTest {
            val id = subscribe(CHANNEL_A)
            youtube.addChannel(
                CHANNEL_A,
                "Channel A",
                videoPages =
                    listOf(
                        listOf(video("a1", daysAgo(1)), video("a2", daysAgo(10))),
                        listOf(video("a3", daysAgo(20)), video("a4", daysAgo(40))),
                        listOf(video("a5", daysAgo(50))),
                    ),
            )

            val report = feed.refresh()

            assertEquals(1, report.refreshed)
            assertEquals(3, report.newVideos)
            // The second page reaches the horizon, so the third is never requested.
            assertEquals(1, youtube.pageCalls)
            assertEquals(listOf("a1", "a2", "a3"), feedIds(WatchedFilter.ALL))
            val subscription = database.subscriptionDao().getAll().single()
            assertEquals("Channel A", subscription.name)
            assertEquals("$CHANNEL_A/avatar.jpg", subscription.avatarUrl)
            val state = database.feedDao().getRefreshStates().single()
            assertEquals(id, state.subscriptionId)
            assertEquals(now, state.fullRefreshedAt)
        }

    @Test
    fun laterRefreshesUseRssAndKeepWhatTheVideosTabKnew() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(
                CHANNEL_A,
                "Channel A",
                videoPages = listOf(listOf(video("a1", daysAgo(1), approximateDate = true))),
                rss =
                    listOf(
                        video("s1", daysAgo(0), durationSeconds = null, isShort = true),
                        video("a1", daysAgo(1) + 5, durationSeconds = null),
                    ),
            )
            feed.refresh()
            now += 1.days.inWholeMilliseconds

            val report = feed.refresh()

            assertEquals(1, youtube.channelCalls.size)
            assertEquals(1, youtube.feedCalls.size)
            assertEquals(1, report.newVideos)
            val a1 = database.videoDao().getByUrl("https://www.youtube.com/watch?v=a1")!!
            assertEquals("RSS has no duration: the known one is kept", 60L, a1.durationSeconds)
            assertEquals("RSS dates are exact and replace approximate ones", false, a1.isUploadDateApproximation)
            assertEquals(listOf("s1", "a1"), feedIds(WatchedFilter.ALL))
            assertEquals(listOf("a1"), feedIds(WatchedFilter.ALL, includeShorts = false))
        }

    @Test
    fun fullRefreshComesBackAfterItsInterval() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(listOf(video("a1", daysAgo(1)))))
            feed.refresh()
            now += 7.days.inWholeMilliseconds

            feed.refresh()

            assertEquals(2, youtube.channelCalls.size)
            assertTrue(youtube.feedCalls.isEmpty())
        }

    @Test
    fun aFailingChannelDoesNotStopTheOthersAndIsRecorded() =
        runTest {
            val a = subscribe(CHANNEL_A)
            val b = subscribe(CHANNEL_B)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(listOf(video("a1", daysAgo(1)))))
            youtube.addChannel(CHANNEL_B, "Channel B", videoPages = listOf(listOf(video("b1", daysAgo(2)))))
            youtube.failing += CHANNEL_B

            val report = feed.refresh()

            assertEquals(1, report.refreshed)
            assertEquals(mapOf(b to "Network"), report.failures)
            assertEquals(listOf("a1"), feedIds(WatchedFilter.ALL))
            val states = database.feedDao().getRefreshStates().associateBy { it.subscriptionId }
            assertNull(states.getValue(a).error)
            assertEquals("Network", states.getValue(b).error)

            youtube.failing.clear()
            feed.refresh()

            assertNull(
                database
                    .feedDao()
                    .getRefreshStates()
                    .single { it.subscriptionId == b }
                    .error,
            )
            assertEquals(listOf("a1", "b1"), feedIds(WatchedFilter.ALL))
        }

    @Test
    fun watchedFilterAndGroups() =
        runTest {
            subscribe(CHANNEL_A)
            val b = subscribe(CHANNEL_B)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(listOf(video("a1", daysAgo(1)))))
            youtube.addChannel(CHANNEL_B, "Channel B", videoPages = listOf(listOf(video("b1", daysAgo(2)))))
            feed.refresh()
            val subscriptions = SubscriptionRepository(database, youtube, now = { now })
            val group = subscriptions.createGroup("Music", iconId = 0, subscriptionIds = setOf(b))

            feed.setWatched(database.videoDao().getByUrl("https://www.youtube.com/watch?v=a1")!!.id, watched = true)

            assertEquals(listOf("b1"), feedIds(WatchedFilter.UNWATCHED))
            assertEquals(listOf("a1"), feedIds(WatchedFilter.WATCHED))
            assertEquals(listOf("b1"), feedIds(WatchedFilter.ALL, groupId = group))
            assertEquals(1, feed.observeUnwatchedCount().first())
        }

    @Test
    fun unsubscribingRemovesTheChannelFromTheFeed() =
        runTest {
            val a = subscribe(CHANNEL_A)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(listOf(video("a1", daysAgo(1)))))
            feed.refresh()

            SubscriptionRepository(database, youtube, now = { now }).unsubscribe(a)

            assertTrue(feedIds(WatchedFilter.ALL).isEmpty())
        }

    @Test
    fun unsubscribingForgetsTheVideosNothingElseUses() =
        runTest {
            val a = subscribe(CHANNEL_A)
            subscribe(CHANNEL_B)
            youtube.addChannel(
                CHANNEL_A,
                "Channel A",
                videoPages =
                    listOf(
                        listOf(video("a1", daysAgo(1)), video("a2", daysAgo(2)), video("shared", daysAgo(3))),
                    ),
            )
            youtube.addChannel(CHANNEL_B, "Channel B", videoPages = listOf(listOf(video("shared", daysAgo(3)))))
            feed.refresh()
            feed.setWatched(database.videoDao().getByUrl("https://www.youtube.com/watch?v=a2")!!.id, watched = true)

            SubscriptionRepository(database, youtube, now = { now }).unsubscribe(a)

            assertEquals(
                setOf("a2", "shared"),
                database.videoDao().getAll().mapTo(HashSet()) { it.url.substringAfter("v=") },
            )
        }

    @Test
    fun videosWithoutADateComeLast() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(
                CHANNEL_A,
                "Channel A",
                videoPages =
                    listOf(
                        listOf(
                            video("undated", daysAgo(0)).copy(uploadDate = null),
                            video("old", daysAgo(9)),
                            video("new", daysAgo(1)),
                        ),
                    ),
            )

            feed.refresh()

            assertEquals(listOf("new", "old", "undated"), feedIds(WatchedFilter.ALL))
        }

    @Test
    fun videosPastTheHorizonArePrunedUnlessTheUserKeptThem() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(
                CHANNEL_A,
                "Channel A",
                videoPages = listOf(listOf(video("a1", daysAgo(1)), video("a2", daysAgo(2)))),
            )
            feed.refresh()
            feed.setWatched(database.videoDao().getByUrl("https://www.youtube.com/watch?v=a2")!!.id, watched = true)
            now += 40.days.inWholeMilliseconds
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(emptyList()), rss = emptyList())

            feed.refresh()

            assertEquals(listOf("https://www.youtube.com/watch?v=a2"), database.videoDao().getAll().map { it.url })
        }

    @Test
    fun leastRecentlyRefreshedSubscriptionsGoFirst() =
        runTest {
            val a = subscribe(CHANNEL_A)
            val b = subscribe(CHANNEL_B)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(emptyList()))
            youtube.addChannel(CHANNEL_B, "Channel B", videoPages = listOf(emptyList()))
            database.feedDao().upsertRefreshState(
                SubscriptionRefreshEntity(a, refreshedAt = now - 1, fullRefreshedAt = now),
            )
            database.feedDao().upsertRefreshState(
                SubscriptionRefreshEntity(b, refreshedAt = now - 2, fullRefreshedAt = now),
            )
            val sequential = feedRepository(policy.copy(concurrency = 1))

            sequential.refresh()

            assertEquals(listOf(CHANNEL_B, CHANNEL_A), youtube.feedCalls)
        }

    @Test
    fun subscriptionsRefreshedMomentsAgoAreSkipped() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(listOf(video("a1", daysAgo(1)))))
            val throttled = feedRepository(policy.copy(minRefreshInterval = 15.minutes))
            throttled.refresh()
            now += 10.minutes.inWholeMilliseconds

            throttled.refresh()

            assertEquals(1, youtube.channelCalls.size)
            assertTrue(youtube.feedCalls.isEmpty())
            now += 5.minutes.inWholeMilliseconds
            throttled.refresh()
            assertEquals(1, youtube.feedCalls.size)
        }

    @Test
    fun aRateLimitStopsTheRefreshAndLeavesTheRestForLater() =
        runTest {
            val a = subscribe(CHANNEL_A)
            val b = subscribe(CHANNEL_B)
            val c = subscribe(CHANNEL_C)
            // Refreshed in the order A, B, C.
            listOf(a to CHANNEL_A, b to CHANNEL_B, c to CHANNEL_C).forEachIndexed { index, (id, url) ->
                youtube.addChannel(url, "Channel $index", videoPages = listOf(emptyList()))
                database.feedDao().upsertRefreshState(
                    SubscriptionRefreshEntity(id, refreshedAt = now - 3 + index, fullRefreshedAt = now),
                )
            }
            youtube.rateLimited += CHANNEL_B

            val report = feedRepository(policy.copy(concurrency = 1)).refresh()

            assertEquals(listOf(CHANNEL_A, CHANNEL_B), youtube.feedCalls)
            assertTrue(report.rateLimited)
            assertEquals(1, report.refreshed)
            assertEquals(1, report.skipped)
            assertEquals(mapOf(b to "BlockedByYouTube"), report.failures)
            assertNull(
                database
                    .feedDao()
                    .getRefreshStates()
                    .single { it.subscriptionId == a }
                    .error,
            )
        }

    @Test
    fun aLostConnectionStopsTheRefresh() =
        runTest {
            val channels = listOf(CHANNEL_A, CHANNEL_B, CHANNEL_C)
            channels.forEach { subscribe(it) }
            youtube.failing += channels

            val report = feedRepository(policy.copy(concurrency = 1, maxNetworkFailures = 2)).refresh()

            assertTrue(report.offline)
            assertFalse(report.rateLimited)
            assertEquals(2, youtube.channelCalls.size)
            assertEquals(1, report.skipped)
        }

    @Test
    fun subscriptionsThatFailedOfflineAreRefreshedOnceTheConnectionIsBack() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(listOf(video("a1", daysAgo(1)))))
            youtube.failing += CHANNEL_A
            val throttled = feedRepository(policy.copy(minRefreshInterval = 15.minutes))
            assertTrue(throttled.refresh().offline)
            youtube.failing.clear()

            val report = throttled.refresh()

            assertEquals(1, report.newVideos)
            assertFalse(report.offline)
        }

    @Test
    fun nothingIsRequestedWhileYouTubeRateLimitsTheApp() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(emptyList()))
            rateLimited = true

            val report = feed.refresh()

            assertTrue(report.rateLimited)
            assertTrue(youtube.channelCalls.isEmpty())
        }

    @Test
    fun fullRefreshesAreCappedPerRun() =
        runTest {
            subscribe(CHANNEL_A)
            subscribe(CHANNEL_B)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(emptyList()))
            youtube.addChannel(CHANNEL_B, "Channel B", videoPages = listOf(emptyList()))

            feedRepository(policy.copy(maxFullRefreshesPerRun = 1)).refresh()

            assertEquals(1, youtube.channelCalls.size)
            assertEquals(1, youtube.feedCalls.size)
            val states = database.feedDao().getRefreshStates()
            assertEquals(1, states.count { it.fullRefreshedAt != null })
        }

    @Test
    fun fullRefreshesAreSpreadOverTime() =
        runTest {
            subscribe(CHANNEL_A)
            youtube.addChannel(CHANNEL_A, "Channel A", videoPages = listOf(emptyList()))
            val spread = feedRepository(policy.copy(fullRefreshSpread = 3.days))
            spread.refresh()

            now += 7.days.inWholeMilliseconds
            spread.refresh()
            assertEquals("Not due yet: the subscription's share of the spread is ahead", 1, youtube.channelCalls.size)

            now += 3.days.inWholeMilliseconds
            spread.refresh()
            assertEquals(2, youtube.channelCalls.size)
        }

    @Test
    fun subscriptionsAreSpacedAndPausedBetweenBatches() =
        runTest {
            listOf(CHANNEL_A, CHANNEL_B, CHANNEL_C).forEach { url ->
                subscribe(url)
                youtube.addChannel(url, url, videoPages = listOf(emptyList()))
            }
            val paced =
                feedRepository(
                    policy.copy(
                        concurrency = 1,
                        spacing = 1.seconds..1.seconds,
                        batchSize = 2,
                        batchPause = 10.seconds..10.seconds,
                    ),
                )

            paced.refresh()

            assertEquals(listOf(1.seconds, 10.seconds), pauses)
        }

    private suspend fun subscribe(url: String): Long =
        database.subscriptionDao().insert(SubscriptionEntity(url = url, name = "Imported", subscribedAt = 0))

    private suspend fun feedIds(
        watched: WatchedFilter,
        groupId: Long? = null,
        includeShorts: Boolean = true,
    ): List<String> =
        feed
            .observeFeed(FeedFilter(groupId, watched, includeShorts), limit = 100)
            .first()
            .map { it.url.substringAfter("v=") }

    private fun daysAgo(days: Int): Long = now - days * DAY

    private companion object {
        const val DAY = 24L * 60 * 60 * 1000
        const val CHANNEL_A = "https://www.youtube.com/channel/UCa"
        const val CHANNEL_B = "https://www.youtube.com/channel/UCb"
        const val CHANNEL_C = "https://www.youtube.com/channel/UCc"
        val NO_PAUSE = Duration.ZERO..Duration.ZERO
    }
}
