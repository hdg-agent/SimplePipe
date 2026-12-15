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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.days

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
        FeedRefreshPolicy(horizon = 30.days, fullRefreshInterval = 7.days, maxPages = 3, concurrency = 2)
    private val feed = FeedRepository(database, youtube, { policy }, now = { now })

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
            val sequential = FeedRepository(database, youtube, { policy.copy(concurrency = 1) }, now = { now })

            sequential.refresh()

            assertEquals(listOf(CHANNEL_B, CHANNEL_A), youtube.feedCalls)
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
    }
}
