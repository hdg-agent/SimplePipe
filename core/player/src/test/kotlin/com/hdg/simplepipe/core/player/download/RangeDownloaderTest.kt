package com.hdg.simplepipe.core.player.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class RangeDownloaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val content = ByteArray(CONTENT_BYTES) { it.toByte() }
    private val server = MockWebServer()
    private val downloader = RangeDownloader(OkHttpClient(), Dispatchers.IO, rangeBytes = 100)
    private val file: File by lazy { folder.root.resolve("video") }
    private val requestedRanges = mutableListOf<String?>()

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun aFileIsReadInSuccessiveRanges() =
        runTest {
            serveRanges()
            val progress = mutableListOf<Pair<Long, Long?>>()

            downloader.download(url(), file) { bytes, total -> progress += bytes to total }

            assertArrayEquals(content, file.readBytes())
            assertEquals(listOf("bytes=0-99", "bytes=100-199", "bytes=200-299"), requestedRanges)
            assertEquals(250L to 250L, progress.last())
        }

    @Test
    fun anInterruptedDownloadGoesOnFromTheBytesOnDisk() =
        runTest {
            serveRanges()
            file.writeBytes(content.copyOf(180))

            downloader.download(url(), file) { _, _ -> }

            assertArrayEquals(content, file.readBytes())
            assertEquals(listOf("bytes=180-279"), requestedRanges)
        }

    @Test
    fun aFileAlreadyCompleteIsLeftAsIs() =
        runTest {
            serveRanges()
            file.writeBytes(content)

            downloader.download(url(), file) { _, _ -> }

            assertArrayEquals(content, file.readBytes())
        }

    @Test
    fun aServerWithoutRangesSendsTheWholeFile() =
        runTest {
            server.enqueue(MockResponse(code = 200, body = "whole"))
            file.writeText("old")

            downloader.download(url(), file) { _, _ -> }

            assertEquals("whole", file.readText())
        }

    @Test
    fun aFileLongerThanTheServersIsDeleted() {
        serveRanges()
        file.writeBytes(ByteArray(CONTENT_BYTES + 1))

        assertThrows(IOException::class.java) {
            runTest { downloader.download(url(), file) { _, _ -> } }
        }

        assertFalse(file.exists())
    }

    @Test
    fun aRefusalKeepsItsCodeAndTheBytesOnDisk() {
        server.enqueue(MockResponse(code = 403))
        file.writeText("start")

        val exception =
            assertThrows(HttpStatusException::class.java) {
                runTest { downloader.download(url(), file) { _, _ -> } }
            }

        assertEquals(403, exception.code)
        assertEquals("start", file.readText())
    }

    private fun url(): String = server.url("/video").toString()

    /** Answers range requests for [content] as YouTube's servers do. */
    private fun serveRanges() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val range = request.headers["Range"]
                    requestedRanges += range
                    val (first, last) = range!!.removePrefix("bytes=").split('-').map(String::toInt)
                    if (first >= content.size) {
                        return MockResponse
                            .Builder()
                            .code(416)
                            .addHeader("Content-Range", "bytes */${content.size}")
                            .build()
                    }
                    val end = minOf(last, content.size - 1)
                    return MockResponse
                        .Builder()
                        .code(206)
                        .addHeader("Content-Range", "bytes $first-$end/${content.size}")
                        .body(Buffer().write(content, first, end - first + 1))
                        .build()
                }
            }
    }

    private companion object {
        const val CONTENT_BYTES = 250
    }
}
