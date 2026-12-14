package com.hdg.simplepipe.core.extractor.network

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

class OkHttpDownloaderTest {
    private val server = MockWebServer()
    private val downloader = OkHttpDownloader(OkHttpClient())

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun sendsTheRequestAndReturnsTheResponse() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .addHeader("X-Test", "yes")
                .body("""{"ok":true}""")
                .build(),
        )
        val headers = mapOf("Content-Type" to listOf("application/json"), "X-Goog-Visitor-Id" to listOf("visitor"))

        val response = downloader.post(server.url("/youtubei/v1/search").toString(), headers, "{}".toByteArray())

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("{}", recorded.body?.utf8())
        assertEquals("visitor", recorded.headers["X-Goog-Visitor-Id"])
        assertEquals(OkHttpDownloader.USER_AGENT, recorded.headers["User-Agent"])
        assertEquals(200, response.responseCode())
        assertEquals("""{"ok":true}""", response.responseBody())
        assertEquals("yes", response.getHeader("X-Test"))
    }

    @Test
    fun requestHeadersReplaceTheDefaultUserAgent() {
        server.enqueue(MockResponse.Builder().code(200).build())

        downloader.get(server.url("/").toString(), mapOf("User-Agent" to listOf("custom")))

        assertEquals("custom", server.takeRequest().headers["User-Agent"])
    }

    @Test(expected = ReCaptchaException::class)
    fun tooManyRequestsIsACaptcha() {
        server.enqueue(MockResponse.Builder().code(429).build())

        downloader.execute(Request.newBuilder().get(server.url("/").toString()).build())
    }
}
