package com.hdg.simplepipe.core.data.work

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.hdg.simplepipe.core.data.FakeYouTubeRepository
import com.hdg.simplepipe.core.data.FakeYouTubeRepository.Companion.video
import com.hdg.simplepipe.core.data.FeedRepository
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FeedRefreshWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database =
        Room
            .inMemoryDatabaseBuilder(context, SimplePipeDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val youtube = FakeYouTubeRepository()
    private val now = 100L * 24 * 60 * 60 * 1000
    private var rateLimited = false
    private val repository =
        FeedRepository(database, youtube, isRateLimited = { rateLimited }, now = { now }, pause = {})

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun refreshesTheFeedAndReportsTheOutcome() =
        runTest {
            database.subscriptionDao().insert(SubscriptionEntity(url = CHANNEL_A, name = "A", subscribedAt = 0))
            database.subscriptionDao().insert(SubscriptionEntity(url = CHANNEL_B, name = "B", subscribedAt = 0))
            youtube.addChannel(CHANNEL_A, "A", videoPages = listOf(listOf(video("a1", now - 1), video("a2", now - 2))))
            youtube.failing += CHANNEL_B

            val result = worker().doWork()

            assertEquals(ListenableWorker.Result.Success::class, result::class)
            val output = (result as ListenableWorker.Result.Success).outputData
            assertEquals(1, output.getInt(FeedRefreshWorker.KEY_REFRESHED, -1))
            assertEquals(1, output.getInt(FeedRefreshWorker.KEY_FAILED, -1))
            assertEquals(2, output.getInt(FeedRefreshWorker.KEY_NEW_VIDEOS, -1))
        }

    @Test
    fun aRateLimitedRefreshIsRetriedLater() =
        runTest {
            database.subscriptionDao().insert(SubscriptionEntity(url = CHANNEL_A, name = "A", subscribedAt = 0))
            rateLimited = true

            val result = worker().doWork()

            assertEquals(ListenableWorker.Result.Retry::class, result::class)
        }

    @Test
    fun aRefreshWithoutConnectionIsRetriedLater() =
        runTest {
            database.subscriptionDao().insert(SubscriptionEntity(url = CHANNEL_A, name = "A", subscribedAt = 0))
            youtube.failing += CHANNEL_A

            val result = worker().doWork()

            assertEquals(ListenableWorker.Result.Retry::class, result::class)
        }

    private fun worker(): FeedRefreshWorker =
        TestListenableWorkerBuilder<FeedRefreshWorker>(context)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = FeedRefreshWorker(appContext, workerParameters, repository)
                },
            ).build()

    private companion object {
        const val CHANNEL_A = "https://www.youtube.com/channel/UCa"
        const val CHANNEL_B = "https://www.youtube.com/channel/UCb"
    }
}
