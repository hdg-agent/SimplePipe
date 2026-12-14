package com.hdg.simplepipe.core.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.FakeYouTubeRepository.Companion.video
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryRepositoriesTest {
    private var now = 1_000L
    private val database =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SimplePipeDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val youtube = FakeYouTubeRepository()
    private val playlists = PlaylistRepository(database)
    private val history = HistoryRepository(database, now = { now })
    private val search = SearchRepository(database, youtube, now = { now })

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun playlistsKeepTheirOrderThroughAddMoveAndRemove() =
        runTest {
            val id = playlists.create(" Music ", firstVideo = video("a", 0).copy(thumbnailUrl = "a.jpg"))
            playlists.add(id, video("b", 0))
            playlists.add(id, video("c", 0))
            // The same video may appear twice.
            playlists.add(id, video("a", 0))

            assertEquals(listOf("a", "b", "c", "a"), entryIds(id))
            val summary = playlists.observePlaylists().first().single()
            assertEquals("Music", summary.name)
            assertEquals(4, summary.videoCount)
            assertEquals("a.jpg", summary.thumbnailUrl)

            playlists.move(id, from = 0, to = 2)
            assertEquals(listOf("b", "c", "a", "a"), entryIds(id))
            playlists.removeAt(id, position = 1)
            assertEquals(listOf("b", "a", "a"), entryIds(id))
            assertEquals(listOf(0, 1, 2), playlists.observeEntries(id).first().map { it.position })
            // Stored once, however many times it is listed.
            assertEquals(3, database.videoDao().getAll().size)
        }

    @Test
    fun membershipAndDeletion() =
        runTest {
            val first = playlists.create("First", firstVideo = video("a", 0))
            val second = playlists.create("Second")
            playlists.add(second, video("a", 0))
            val url = video("a", 0).url

            assertEquals(setOf(first, second), playlists.observePlaylistsContaining(url).first())

            playlists.rename(second, "Renamed")
            assertEquals("Renamed", playlists.observeName(second).first())
            playlists.delete(first)
            assertEquals(setOf(second), playlists.observePlaylistsContaining(url).first())
            assertNull(playlists.observeName(first).first())
        }

    @Test
    fun bookmarkingTwiceRefreshesTheBookmark() =
        runTest {
            playlists.bookmark(remotePlaylist(name = "Old name", count = 3))
            playlists.bookmark(remotePlaylist(name = "New name", count = 5))

            val bookmark = playlists.observeBookmarks().first().single()
            assertEquals("New name", bookmark.name)
            assertEquals(5L, bookmark.videoCount)
            assertEquals(bookmark, playlists.observeBookmark(PLAYLIST_URL).first())

            playlists.removeBookmark(bookmark.id)
            assertNull(playlists.observeBookmark(PLAYLIST_URL).first())
        }

    @Test
    fun historyCountsRepeatsAndListsTheLatestFirst() =
        runTest {
            history.record(video("a", 0))
            now += 10
            history.record(video("a", 0))
            now += 10
            history.record(video("b", 0))
            now += 10
            history.record(video("a", 0))

            val entries = history.observeHistory(limit = 10).first()
            assertEquals(listOf("a", "b"), entries.map { it.video.url.substringAfter("v=") })
            assertEquals(3L, entries[0].watchCount)
            assertEquals(now, entries[0].lastWatchedAt)
            // Playing "a" twice in a row is one entry repeated, not two entries.
            assertEquals(3, database.watchHistoryDao().getAll().size)

            history.remove(entries[0].video.videoId)
            assertEquals(
                listOf("b"),
                history.observeHistory(limit = 10).first().map { it.video.url.substringAfter("v=") },
            )
        }

    @Test
    fun searchRemembersQueriesAndMatchesPrefixesLiterally() =
        runTest {
            search.search(" 100% cotton ", SearchFilter.ALL)
            now += 10
            search.search("100 things", SearchFilter.ALL)
            now += 10
            search.search("100% cotton", SearchFilter.VIDEOS)

            assertEquals(listOf("100% cotton", "100 things", "100% cotton"), youtube.searchCalls)
            assertEquals(listOf("100% cotton", "100 things"), search.observeHistory("", limit = 10).first())
            // "%" is not a wildcard.
            assertEquals(listOf("100% cotton"), search.observeHistory("100%", limit = 10).first())

            search.forget("100% cotton")
            assertEquals(listOf("100 things"), search.observeHistory("1", limit = 10).first())
            search.clearHistory()
            assertTrue(search.observeHistory("", limit = 10).first().isEmpty())
        }

    private suspend fun entryIds(playlistId: Long): List<String> =
        playlists.observeEntries(playlistId).first().map { it.video.url.substringAfter("v=") }

    private fun remotePlaylist(
        name: String,
        count: Long,
    ) = PlaylistDetails(
        url = PLAYLIST_URL,
        name = name,
        thumbnailUrl = null,
        uploaderName = "Someone",
        uploaderUrl = null,
        videoCount = count,
        videos = ListPage.EMPTY,
    )

    private companion object {
        const val PLAYLIST_URL = "https://www.youtube.com/playlist?list=PL1"
    }
}
