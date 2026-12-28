package com.hdg.simplepipe.core.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.FakeYouTubeRepository.Companion.video
import com.hdg.simplepipe.core.data.model.DownloadError
import com.hdg.simplepipe.core.data.model.DownloadState
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.extractor.model.SubtitleTrack
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DownloadRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var now = 1_000L
    private var scheduled = 0
    private val database =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SimplePipeDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val repository by lazy {
        DownloadRepository(database, folder.root, scheduler = { scheduled++ }, now = { now++ })
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun videosAreDownloadedInTheOrderTheyWereAskedFor() =
        runTest {
            repository.download(VIDEO_A)
            repository.download(VIDEO_B)
            // Asking again changes nothing.
            repository.download(VIDEO_A)

            assertEquals(3, scheduled)
            assertEquals(listOf(VIDEO_B.url, VIDEO_A.url), repository.observeDownloads().first().map { it.video.url })
            val first = repository.next()!!
            assertEquals(VIDEO_A.url, first.url)
            repository.complete(first.videoId, subtitles = null)
            assertEquals(VIDEO_B.url, repository.next()?.url)
        }

    @Test
    fun aCompletedDownloadGivesItsFilesAndTheirSize() =
        runTest {
            repository.download(VIDEO_A)
            assertEquals(DownloadState.QUEUED, repository.observeState(VIDEO_A.url).first())
            assertNull(repository.media(VIDEO_A.url))

            val pending = writeFiles(videoBytes = 700, audioBytes = 300)
            repository.setProgress(pending, downloadedBytes = 400, totalBytes = 1_000, height = 720)
            val running = repository.observeDownloads().first().single()
            assertEquals(DownloadState.DOWNLOADING, running.state)
            assertEquals(400L, running.downloadedBytes)
            assertNull(repository.media(VIDEO_A.url))

            assertTrue(repository.complete(pending, SUBTITLES))

            val download = repository.observeDownloads().first().single()
            assertEquals(DownloadState.COMPLETED, download.state)
            assertEquals(1_000L, download.downloadedBytes)
            assertEquals(720, download.height)
            assertEquals(1_000L, repository.observeTotalBytes().first())
            val media = repository.media(VIDEO_A.url)!!
            assertEquals(700L, media.video.length())
            assertEquals(300L, media.audio?.length())
            // The subtitle file itself is missing.
            assertNull(media.subtitles)
            assertNull(repository.media(VIDEO_B.url))
        }

    @Test
    fun savedSubtitlesComeWithTheVideo() =
        runTest {
            repository.download(VIDEO_A)
            val id = writeFiles(videoBytes = 10, audioBytes = 10)
            val file = folder.root.resolve("$id/${DownloadRepository.SUBTITLES_FILE}").apply { writeText("subtitles") }
            repository.complete(id, SUBTITLES)

            val subtitles = repository.media(VIDEO_A.url)?.subtitles
            assertEquals("fr", subtitles?.languageTag)
            assertEquals(SUBTITLES.mimeType, subtitles?.mimeType)
            assertEquals(file.toURI().toString(), subtitles?.url)
        }

    @Test
    fun deletingFreesTheSpaceAndStopsTheDownload() =
        runTest {
            repository.download(VIDEO_A)
            val id = writeFiles(videoBytes = 10, audioBytes = 10)

            repository.delete(id)

            assertFalse(folder.root.resolve("$id").exists())
            assertNull(repository.observeState(VIDEO_A.url).first())
            assertEquals(0L, repository.observeTotalBytes().first())
            assertFalse(repository.setProgress(id, downloadedBytes = 20, totalBytes = 20, height = 720))
            assertFalse(repository.complete(id, subtitles = null))
        }

    @Test
    fun aFailedDownloadWaitsForTheUserToRetry() =
        runTest {
            repository.download(VIDEO_A)
            val id = repository.next()!!.videoId
            repository.fail(id, DownloadError.STORAGE)

            assertNull(repository.next())
            val failed = repository.observeDownloads().first().single()
            assertEquals(DownloadState.FAILED, failed.state)
            assertEquals(DownloadError.STORAGE, failed.error)

            repository.retry(id)

            assertEquals(id, repository.next()?.videoId)
            assertNull(
                repository
                    .observeDownloads()
                    .first()
                    .single()
                    .error,
            )
        }

    @Test
    fun orphanFilesAreDeleted() =
        runTest {
            repository.download(VIDEO_A)
            val id = writeFiles(videoBytes = 10, audioBytes = 10)
            val orphan = folder.newFolder("999")

            repository.deleteOrphanFiles()

            assertFalse(orphan.exists())
            assertTrue(folder.root.resolve("$id/${DownloadRepository.VIDEO_FILE}").exists())
        }

    @Test
    fun cleaningTheFeedKeepsDownloadedVideos() =
        runTest {
            repository.download(VIDEO_A)
            val id = repository.next()!!.videoId

            database.feedDao().deleteOldFeedVideos(before = Long.MAX_VALUE)

            assertNotNull(database.videoDao().getById(id))
            assertEquals(1, repository.observeDownloads().first().size)
        }

    /** Writes the files of the next video, as the downloader does, and returns its id. */
    private suspend fun writeFiles(
        videoBytes: Int,
        audioBytes: Int,
    ): Long {
        val pending = repository.next()!!
        pending.folder.mkdirs()
        pending.folder.resolve(DownloadRepository.VIDEO_FILE).writeBytes(ByteArray(videoBytes))
        pending.folder.resolve(DownloadRepository.AUDIO_FILE).writeBytes(ByteArray(audioBytes))
        return pending.videoId
    }

    private companion object {
        val VIDEO_A = video("a", uploadedAt = 0)
        val VIDEO_B = video("b", uploadedAt = 0)
        val SUBTITLES =
            SubtitleTrack(
                url = "https://www.youtube.com/api/timedtext",
                mimeType = "text/vtt",
                languageTag = "fr",
                label = "French",
                isAutoGenerated = false,
            )
    }
}
