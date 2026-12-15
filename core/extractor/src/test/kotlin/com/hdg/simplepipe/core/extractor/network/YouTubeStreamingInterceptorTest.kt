package com.hdg.simplepipe.core.extractor.network

import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeStreamingInterceptorTest {
    private val interceptor = YouTubeStreamingInterceptor()

    @Test
    fun streamRequestsBecomeNumberedPostsWithTheClientUserAgent() {
        val request =
            Request
                .Builder()
                .url("https://rr3---sn-abc.googlevideo.com/videoplayback?itag=140&c=VISIONOS")
                .header("Range", "bytes=0-631")
                .build()

        val first = interceptor.rewrite(request)
        val second = interceptor.rewrite(request)

        assertEquals("POST", first.method)
        assertArrayEquals(byteArrayOf(0x78, 0), Buffer().also { first.body!!.writeTo(it) }.readByteArray())
        assertEquals("0", first.url.queryParameter("rn"))
        assertEquals("1", second.url.queryParameter("rn"))
        assertEquals("bytes=0-631", first.header("Range"))
        assertEquals("2", first.header("Content-Length"))
        assertTrue(first.header("User-Agent")!!.startsWith("com.google.visionos.youtube/"))
    }

    @Test
    fun keepsAnExistingRequestNumberAndHlsSegmentPaths() {
        val numbered =
            interceptor.rewrite(
                Request.Builder().url("https://rr3---sn-abc.googlevideo.com/videoplayback?itag=140&rn=7").build(),
            )
        val segment =
            interceptor.rewrite(
                Request.Builder().url("https://rr3---sn-abc.googlevideo.com/videoplayback/id/abc/itag/96/sq/3").build(),
            )

        assertEquals(listOf("7"), numbered.url.queryParameterValues("rn"))
        assertEquals(null, segment.url.queryParameter("rn"))
        assertEquals(OkHttpDownloader.USER_AGENT, segment.header("User-Agent"))
    }
}
