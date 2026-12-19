package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.model.YouTubeLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeLinksTest {
    @Test
    fun readsEveryFormOfVideoLinkAsTheCanonicalWatchUrl() {
        listOf(
            "https://www.youtube.com/watch?v=$ID",
            "https://youtube.com/watch?v=$ID&feature=share",
            "https://m.youtube.com/watch?v=$ID",
            "https://youtu.be/$ID",
            "https://youtu.be/$ID?si=AbCdEfGh",
            "https://www.youtube.com/shorts/$ID",
            "https://www.youtube.com/live/$ID",
            "https://www.youtube.com/embed/$ID",
            "https://www.youtube-nocookie.com/embed/$ID",
            "https://music.youtube.com/watch?v=$ID",
        ).forEach { link ->
            assertEquals(link, YouTubeLink.Video(WATCH, startSeconds = null), YouTubeLinks.parse(link))
        }
    }

    @Test
    fun keepsTheStartTimeOfAVideoLink() {
        assertEquals(YouTubeLink.Video(WATCH, 90), YouTubeLinks.parse("https://youtu.be/$ID?t=90"))
        assertEquals(YouTubeLink.Video(WATCH, 90), YouTubeLinks.parse("https://www.youtube.com/watch?v=$ID&t=1m30s"))
        assertEquals(
            YouTubeLink.Video(WATCH, 3_723),
            YouTubeLinks.parse("https://www.youtube.com/watch?v=$ID#t=1h2m3s"),
        )
        assertEquals(YouTubeLink.Video(WATCH, 42), YouTubeLinks.parse("https://www.youtube.com/embed/$ID?start=42"))
        assertEquals(YouTubeLink.Video(WATCH, null), YouTubeLinks.parse("https://youtu.be/$ID?t=0"))
    }

    @Test
    fun readsAVideoInAPlaylistAsTheVideo() {
        val link = YouTubeLinks.parse("https://www.youtube.com/watch?v=$ID&list=$PLAYLIST_ID&index=3")

        assertEquals(YouTubeLink.Video(WATCH, null), link)
    }

    @Test
    fun readsChannelLinks() {
        assertEquals(
            YouTubeLink.Channel("https://www.youtube.com/channel/$CHANNEL_ID"),
            YouTubeLinks.parse("https://www.youtube.com/channel/$CHANNEL_ID/videos"),
        )
        val handle = YouTubeLinks.parse("https://m.youtube.com/@kurzgesagt")
        assertTrue("$handle", handle is YouTubeLink.Channel && handle.url.endsWith("/@kurzgesagt"))
        val user = YouTubeLinks.parse("https://www.youtube.com/user/Kurzgesagt")
        assertTrue("$user", user is YouTubeLink.Channel && user.url.endsWith("/user/Kurzgesagt"))
    }

    @Test
    fun readsPlaylistLinks() {
        assertEquals(
            YouTubeLink.Playlist("https://www.youtube.com/playlist?list=$PLAYLIST_ID"),
            YouTubeLinks.parse("https://youtube.com/playlist?list=$PLAYLIST_ID&si=xyz"),
        )
    }

    @Test
    fun findsTheLinkInASharedMessage() {
        assertEquals(
            YouTubeLink.Video(WATCH, null),
            YouTubeLinks.parse("Look at this one: https://youtu.be/$ID."),
        )
        assertEquals(YouTubeLink.Video(WATCH, null), YouTubeLinks.parse("(youtube.com/watch?v=$ID)"))
    }

    @Test
    fun ignoresAnythingElse() {
        assertNull(YouTubeLinks.parse("https://example.com/watch?v=$ID"))
        assertNull(YouTubeLinks.parse("https://www.youtube.com/feed/trending"))
        assertNull(YouTubeLinks.parse("just some words"))
        assertNull(YouTubeLinks.parse(""))
        assertNull(YouTubeLinks.parse("https://%%%"))
    }

    @Test
    fun tellsALinkFromASearchQuery() {
        assertTrue(YouTubeLinks.isLinkOnly("  https://youtu.be/$ID "))
        assertFalse(YouTubeLinks.isLinkOnly("rick astley https://youtu.be/$ID"))
        assertFalse(YouTubeLinks.isLinkOnly("never gonna give you up"))
    }

    @Test
    fun parsesYouTubeTimes() {
        assertEquals(123L, YouTubeLinks.parseTime("123"))
        assertEquals(123L, YouTubeLinks.parseTime("123s"))
        assertEquals(3_723L, YouTubeLinks.parseTime("1h2m3s"))
        assertEquals(120L, YouTubeLinks.parseTime("2m"))
        assertNull(YouTubeLinks.parseTime("soon"))
        assertNull(YouTubeLinks.parseTime(""))
        assertNull(YouTubeLinks.parseTime("-5"))
    }

    private companion object {
        const val ID = "dQw4w9WgXcQ"
        const val WATCH = "https://www.youtube.com/watch?v=$ID"
        const val CHANNEL_ID = "UCsXVk37bltHxD1rDPwtNM8Q"
        const val PLAYLIST_ID = "PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI"
    }
}
