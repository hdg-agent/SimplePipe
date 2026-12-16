package com.hdg.simplepipe.core.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.FakeYouTubeRepository.Companion.video
import com.hdg.simplepipe.core.data.model.VideoState
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlaybackRepositoryTest {
    private var now = 1_000L
    private val database =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SimplePipeDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val history = HistoryRepository(database, now = { now })
    private val playback = PlaybackRepository(database, history, now = { now })

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun startRecordsTheHistoryAndResumesWhereTheVideoWasLeft() =
        runTest {
            val video = video("a", 0, durationSeconds = 600)

            assertEquals(0L, playback.start(video))
            playback.savePosition(video.url, positionMs = 125_000, durationMs = 600_000)
            now += 1
            assertEquals(125_000L, playback.start(video))

            val entry = history.observeHistory(10).first().single()
            assertEquals(2L, entry.watchCount)
            assertEquals(125_000L, entry.video.positionMs)
        }

    @Test
    fun statesAreObservedByUrlForWatchedOrStartedVideosOnly() =
        runTest {
            val started = video("a", 0, durationSeconds = 600)
            val finished = video("b", 0, durationSeconds = 600)
            val untouched = video("c", 0, durationSeconds = 600)
            listOf(started, finished, untouched).forEach { playback.start(it) }
            playback.savePosition(started.url, positionMs = 125_000, durationMs = 600_000)
            playback.savePosition(finished.url, positionMs = 599_000, durationMs = 600_000)

            val states = playback.observeStates(listOf(started.url, finished.url, untouched.url, "unknown")).first()

            assertEquals(
                mapOf(
                    started.url to VideoState(watched = false, positionMs = 125_000),
                    finished.url to VideoState(watched = true, positionMs = 0),
                ),
                states,
            )
            assertEquals(emptyMap<String, VideoState>(), playback.observeStates(emptyList()).first())
        }

    @Test
    fun playingToTheEndMarksWatchedAndRestartsFromTheBeginning() =
        runTest {
            val video = video("a", 0, durationSeconds = 600)
            playback.start(video)

            playback.savePosition(video.url, positionMs = 595_000, durationMs = 600_000)

            val entry =
                history
                    .observeHistory(10)
                    .first()
                    .single()
                    .video
            assertTrue(entry.watched)
            assertEquals(0L, entry.positionMs)
            assertEquals(0L, playback.start(video))
        }

    @Test
    fun ignoresLiveStreamsFirstSecondsAndUnknownVideos() =
        runTest {
            val video = video("a", 0, durationSeconds = 600)
            playback.start(video)

            playback.savePosition(video.url, positionMs = 60_000, durationMs = 0)
            playback.savePosition(video.url, positionMs = 3_000, durationMs = 600_000)
            playback.savePosition(video("unknown", 0).url, positionMs = 60_000, durationMs = 600_000)

            val entry =
                history
                    .observeHistory(10)
                    .first()
                    .single()
                    .video
            assertEquals(0L, entry.positionMs)
            assertFalse(entry.watched)
            assertEquals(1, database.videoDao().getAll().size)
        }

    @Test
    fun withHistoryOffStoresPositionsWithoutHistoryEntries() =
        runTest {
            val private = PlaybackRepository(database, history, recordHistory = { false }, now = { now })
            val video = video("a", 0, durationSeconds = 600)

            assertEquals(0L, private.start(video))
            private.savePosition(video.url, positionMs = 125_000, durationMs = 600_000)

            assertTrue(history.observeHistory(10).first().isEmpty())
            assertEquals(125_000L, private.start(video))
        }

    @Test
    fun withResumeOffStartsFromTheBeginning() =
        runTest {
            val fromStart = PlaybackRepository(database, history, resumePlayback = { false }, now = { now })
            val video = video("a", 0, durationSeconds = 600)
            fromStart.start(video)
            fromStart.savePosition(video.url, positionMs = 125_000, durationMs = 600_000)

            assertEquals(0L, fromStart.start(video))
            assertEquals(125_000L, playback.start(video))
        }

    @Test
    fun finishedMeansTheLastTenSecondsOrNinetyFivePercent() {
        assertTrue(PlaybackRepository.isFinished(positionMs = 50_000, durationMs = 60_000))
        assertFalse(PlaybackRepository.isFinished(positionMs = 49_999, durationMs = 60_000))
        assertTrue(PlaybackRepository.isFinished(positionMs = 3_420_000, durationMs = 3_600_000))
        assertFalse(PlaybackRepository.isFinished(positionMs = 3_000_000, durationMs = 3_600_000))
    }
}
