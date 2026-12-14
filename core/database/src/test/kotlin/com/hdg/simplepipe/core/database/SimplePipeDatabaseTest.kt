package com.hdg.simplepipe.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.database.model.PlaylistEntity
import com.hdg.simplepipe.core.database.model.PlaylistItemEntity
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import com.hdg.simplepipe.core.database.model.WatchHistoryEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The bundled SQLite driver ships Android native libraries only; JVM tests use the platform
// driver provided by Robolectric. Schema and queries are the same.
@RunWith(RobolectricTestRunner::class)
class SimplePipeDatabaseTest {
    private lateinit var database: SimplePipeDatabase

    @Before
    fun setUp() {
        database =
            Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SimplePipeDatabase::class.java)
                .setDriver(AndroidSQLiteDriver())
                .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun subscribingTwiceToTheSameChannelKeepsOneSubscription() =
        runTest {
            val dao = database.subscriptionDao()
            val first = dao.insert(subscription("https://www.youtube.com/channel/UC1", "Alpha"))
            val second = dao.insert(subscription("https://www.youtube.com/channel/UC1", "Alpha again"))

            assertTrue(first > 0)
            assertEquals(-1L, second)
            assertEquals(listOf("Alpha"), dao.getAll().map { it.name })
        }

    @Test
    fun subscriptionsAreSortedByNameIgnoringCase() =
        runTest {
            val dao = database.subscriptionDao()
            dao.insert(subscription("https://www.youtube.com/channel/UC1", "beta"))
            dao.insert(subscription("https://www.youtube.com/channel/UC2", "Alpha"))
            dao.insert(subscription("https://www.youtube.com/channel/UC3", "Gamma"))

            assertEquals(listOf("Alpha", "beta", "Gamma"), dao.getAll().map { it.name })
        }

    @Test
    fun upsertByUrlKeepsTheVideoId() =
        runTest {
            val dao = database.videoDao()
            val id = dao.upsertByUrl(video("https://www.youtube.com/watch?v=a", "Old title"))
            val sameId = dao.upsertByUrl(video("https://www.youtube.com/watch?v=a", "New title"))

            assertEquals(id, sameId)
            assertEquals("New title", dao.getById(id)?.title)
        }

    @Test
    fun watchedFlagAndPositionAreIndependent() =
        runTest {
            val videoId = database.videoDao().upsertByUrl(video("https://www.youtube.com/watch?v=a"))
            val states = database.videoStateDao()

            states.setPosition(videoId, positionMs = 42_000, now = 1)
            states.setWatched(videoId, watched = true, now = 2)
            states.setWatched(videoId, watched = false, now = 3)

            val state = states.get(videoId)
            assertFalse(state!!.watched)
            assertEquals(42_000L, state.positionMs)
            assertEquals(3L, state.updatedAt)
        }

    @Test
    fun deletingAVideoRemovesItsStateHistoryAndPlaylistEntries() =
        runTest {
            val videoId = database.videoDao().upsertByUrl(video("https://www.youtube.com/watch?v=a"))
            database.videoStateDao().setWatched(videoId, watched = true, now = 1)
            database.watchHistoryDao().insertAll(listOf(WatchHistoryEntity(videoId = videoId, watchedAt = 1)))
            val playlistId = database.playlistDao().insert(PlaylistEntity(name = "Later", thumbnailVideoId = videoId))
            database.playlistDao().insertItems(listOf(PlaylistItemEntity(playlistId, position = 0, videoId = videoId)))

            database.videoDao().delete(videoId)

            assertNull(database.videoStateDao().get(videoId))
            assertTrue(database.watchHistoryDao().getAll().isEmpty())
            assertTrue(database.playlistDao().getItems(playlistId).isEmpty())
            assertNull(
                database
                    .playlistDao()
                    .getAll()
                    .single()
                    .thumbnailVideoId,
            )
        }

    @Test
    fun playlistItemsKeepTheirOrderAndDuplicates() =
        runTest {
            val a = database.videoDao().upsertByUrl(video("https://www.youtube.com/watch?v=a"))
            val b = database.videoDao().upsertByUrl(video("https://www.youtube.com/watch?v=b"))
            val playlistId = database.playlistDao().insert(PlaylistEntity(name = "Mix"))
            database.playlistDao().insertItems(
                listOf(
                    PlaylistItemEntity(playlistId, position = 2, videoId = a),
                    PlaylistItemEntity(playlistId, position = 0, videoId = b),
                    PlaylistItemEntity(playlistId, position = 1, videoId = a),
                ),
            )

            assertEquals(listOf(b, a, a), database.playlistDao().getItems(playlistId).map { it.videoId })
        }

    private fun subscription(
        url: String,
        name: String,
    ) = SubscriptionEntity(url = url, name = name, subscribedAt = 0)

    private fun video(
        url: String,
        title: String = "Title",
    ) = VideoEntity(
        url = url,
        title = title,
        streamType = "VIDEO_STREAM",
        durationSeconds = 60,
        uploaderName = "Uploader",
    )
}
