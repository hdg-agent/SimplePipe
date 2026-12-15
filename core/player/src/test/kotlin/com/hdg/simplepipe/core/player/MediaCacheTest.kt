package com.hdg.simplepipe.core.player

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MediaCacheTest {
    @Test
    fun aStreamKeepsItsKeyAcrossExtractions() {
        val first = stream("expire=1700000000&ip=1.2.3.4&sig=AAA")
        val second = stream("expire=1700020000&ip=5.6.7.8&sig=BBB")

        assertEquals("yt:o-ABC:137::1699000000000000", youTubeCacheKey(first))
        assertEquals(youTubeCacheKey(first), youTubeCacheKey(second))
    }

    @Test
    fun audioTracksOfOneFormatHaveTheirOwnKeys() {
        val french = stream("xtags=acont%3Ddubbed%3Alang%3Dfr")
        val english = stream("xtags=acont%3Doriginal%3Alang%3Den")

        assertNotEquals(youTubeCacheKey(french), youTubeCacheKey(english))
    }

    @Test
    fun liveStreamsAndOtherUrlsAreNotCached() {
        assertNull(youTubeCacheKey(stream("live=1")))
        assertNull(youTubeCacheKey(stream("source=yt_live_broadcast")))
        assertNull(youTubeCacheKey(Uri.parse("https://manifest.googlevideo.com/api/manifest/hls_playlist/id/x")))
        assertNull(youTubeCacheKey(Uri.parse("https://www.youtube.com/api/timedtext?v=abc&lang=en")))
        assertNull(youTubeCacheKey(Uri.parse("https://evil.example/videoplayback?id=o-ABC&itag=137")))
        assertNull(youTubeCacheKey(Uri.parse("https://rr1---sn-abc.googlevideo.com/videoplayback?itag=137")))
    }

    private fun stream(extra: String): Uri =
        Uri.parse(
            "https://rr1---sn-abc.googlevideo.com/videoplayback?id=o-ABC&itag=137&lmt=1699000000000000&$extra",
        )
}
