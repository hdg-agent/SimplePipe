package com.hdg.simplepipe.core.extractor.network

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Dns
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.net.InetAddress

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

    @Test
    fun aYouTubeRateLimitIsRecordedWithItsRetryAfter() {
        val session = YouTubeSession(clock = { 0L })
        val youtube = youTubeDownloader(session)
        server.enqueue(
            MockResponse
                .Builder()
                .code(429)
                .addHeader("Retry-After", "3600")
                .build(),
        )

        assertThrows(ReCaptchaException::class.java) { youtube.get(youTubeUrl("/watch?v=abc&pbj=1")) }

        val block = session.block.value!!
        assertEquals(3_600_000L, block.until)
        assertEquals(youTubeUrl("/watch?v=abc"), block.verificationUrl)
        assertTrue(session.isCoolingDown())

        server.enqueue(MockResponse.Builder().code(200).build())
        youtube.get(youTubeUrl("/"))
        assertNull(session.block.value)
    }

    @Test
    fun verificationCookiesGoToYouTubeWithTheExtractorsOwn() {
        val session = YouTubeSession(initialCookies = "GOOGLE_ABUSE_EXEMPTION=ID=1")
        server.enqueue(MockResponse.Builder().code(200).build())
        server.enqueue(MockResponse.Builder().code(200).build())

        youTubeDownloader(session).get(youTubeUrl("/"), mapOf("Cookie" to listOf("SOCS=consent")))
        OkHttpDownloader(OkHttpClient(), session).get(server.url("/").toString())

        assertEquals("SOCS=consent; GOOGLE_ABUSE_EXEMPTION=ID=1", server.takeRequest().headers["Cookie"])
        assertNull("Not sent to other hosts", server.takeRequest().headers["Cookie"])
    }

    @Test
    fun visitorIdentitiesAreRequestedOnce() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body("""{"responseContext":{"visitorData":"v1"}}""")
                .build(),
        )
        val url = server.url("/youtubei/v1/visitor_id").toString()

        val first = downloader.post(url, emptyMap(), "{}".toByteArray())
        val second = downloader.post(url, emptyMap(), "{}".toByteArray())

        assertEquals(1, server.requestCount)
        assertEquals(first.responseBody(), second.responseBody())
    }

    @Test
    fun theVerificationPageIsOneABrowserCanOpen() {
        fun urlFor(request: Request) = OkHttpDownloader.verificationUrl(request)

        assertEquals(
            "https://www.youtube.com/watch?v=abc",
            urlFor(Request.newBuilder().get("https://www.youtube.com/watch?v=abc&pbj=1").build()),
        )
        assertEquals(
            "https://www.youtube.com/",
            urlFor(Request.newBuilder().post("https://www.youtube.com/youtubei/v1/player", null).build()),
        )
        assertEquals(
            "https://www.youtube.com/",
            urlFor(Request.newBuilder().get("https://youtubei.googleapis.com/youtubei/v1/next").build()),
        )
    }

    @Test
    fun youTubeHosts() {
        assertTrue(OkHttpDownloader.isYouTubeHost("https://www.youtube.com/watch?v=a"))
        assertTrue(OkHttpDownloader.isYouTubeHost("https://youtubei.googleapis.com/youtubei/v1/player"))
        assertTrue(OkHttpDownloader.isYouTubeHost("https://www.google.com/sorry/index"))
        assertFalse(OkHttpDownloader.isYouTubeHost("https://notyoutube.com/"))
        assertFalse(OkHttpDownloader.isYouTubeHost("https://rr1---sn-a.googlevideo.com/videoplayback"))
    }

    /** A downloader whose requests to www.youtube.com reach [server]. */
    private fun youTubeDownloader(session: YouTubeSession): OkHttpDownloader {
        val client =
            OkHttpClient
                .Builder()
                .dns { host ->
                    if (host ==
                        YOUTUBE_HOST
                    ) {
                        InetAddress.getAllByName(server.hostName).toList()
                    } else {
                        Dns.SYSTEM.lookup(host)
                    }
                }.build()
        return OkHttpDownloader(client, session)
    }

    private fun youTubeUrl(pathAndQuery: String): String = "http://$YOUTUBE_HOST:${server.port}$pathAndQuery"

    private companion object {
        const val YOUTUBE_HOST = "www.youtube.com"
    }
}
