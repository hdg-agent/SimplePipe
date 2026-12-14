package com.hdg.simplepipe.core.extractor.internal

import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.Description
import com.hdg.simplepipe.core.extractor.model.SearchResult
import com.hdg.simplepipe.core.extractor.model.UploadDate
import com.hdg.simplepipe.core.extractor.model.VideoType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.Image.ResolutionLevel
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.localization.DateWrapper
import org.schabi.newpipe.extractor.stream.ContentAvailability
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.time.Instant
import org.schabi.newpipe.extractor.stream.Description as NewPipeDescription

class MappersTest {
    @Test
    fun picksTheSmallestImageThatIsHighEnough() {
        val images = listOf(image("small", 90), image("large", 720), image("medium", 360), image("unknown", -1))

        assertEquals("medium", images.preferredUrl(minHeight = 300))
        assertEquals("large", images.preferredUrl(minHeight = 1_000))
        assertEquals("large", images.largestUrl())
        assertEquals("unknown", listOf(image("unknown", -1)).preferredUrl(minHeight = 300))
        assertNull(emptyList<Image>().preferredUrl(minHeight = 300))
    }

    @Test
    fun mapsAVideoAndTurnsUnknownValuesIntoNull() {
        val item =
            StreamInfoItem(0, "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "Title", StreamType.VIDEO_STREAM).apply {
                duration = -1
                viewCount = -1
                uploaderName = ""
                uploaderUrl = "https://www.youtube.com/channel/UCuAXFkgsw1L7xaCfnd5JJOw"
                uploadDate = DateWrapper(Instant.ofEpochMilli(1_000), true)
                textualUploadDate = "3 weeks ago"
                contentAvailability = ContentAvailability.MEMBERSHIP
            }

        val video = item.toVideoItem()

        assertNull(video.durationSeconds)
        assertNull(video.viewCount)
        assertNull(video.uploaderName)
        assertEquals(UploadDate(1_000, isApproximation = true, text = "3 weeks ago"), video.uploadDate)
        assertEquals(Availability.MEMBERS_ONLY, video.availability)
        assertEquals(VideoType.VIDEO, video.type)
        assertFalse(video.isShort)
    }

    @Test
    fun shortsAreStoredUnderTheirWatchUrl() {
        val item = StreamInfoItem(0, "https://www.youtube.com/shorts/b1EMX3wyqCY", "Short", StreamType.VIDEO_STREAM)

        val video = item.toVideoItem()

        assertEquals("https://www.youtube.com/watch?v=b1EMX3wyqCY", video.url)
        assertTrue(video.isShort)
    }

    @Test
    fun mapsStreamTypes() {
        assertEquals(VideoType.LIVE, StreamType.LIVE_STREAM.toVideoType())
        assertEquals(VideoType.PAST_LIVE, StreamType.POST_LIVE_STREAM.toVideoType())
        assertEquals(VideoType.VIDEO, StreamType.VIDEO_STREAM.toVideoType())
        assertEquals("POST_LIVE_STREAM", VideoType.PAST_LIVE.newPipeName)
    }

    @Test
    fun keepsOnlyVideosChannelsAndPlaylistsInSearchResults() {
        val channel =
            ChannelInfoItem(0, "https://www.youtube.com/channel/UC1", "Channel").apply {
                subscriberCount = 1_234
                streamCount = -1
                isVerified = true
            }

        val result = channel.toSearchResult() as SearchResult.Channel

        assertEquals(1_234L, result.item.subscriberCount)
        assertNull(result.item.videoCount)
        assertTrue(result.item.isVerified)
    }

    @Test
    fun mapsVideoDetailsWithRelatedVideosOnly() {
        val info =
            StreamInfo(
                0,
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "https://youtu.be/dQw4w9WgXcQ",
                StreamType.VIDEO_STREAM,
                "dQw4w9WgXcQ",
                "Title",
                18,
            ).apply {
                duration = 212
                likeCount = 10
                uploaderSubscriberCount = -1
                description = NewPipeDescription.of("<b>Hi</b>", NewPipeDescription.Type.HTML)
                tags = listOf("music")
                relatedItems =
                    listOf(
                        StreamInfoItem(
                            0,
                            "https://www.youtube.com/watch?v=aaaaaaaaaaa",
                            "Related",
                            StreamType.VIDEO_STREAM,
                        ),
                        ChannelInfoItem(0, "https://www.youtube.com/channel/UC1", "Channel"),
                    )
            }

        val details = info.toVideoDetails()

        assertEquals(212L, details.item.durationSeconds)
        assertEquals(10L, details.likeCount)
        assertNull(details.uploaderSubscriberCount)
        assertEquals(18, details.ageLimit)
        assertEquals(Description("<b>Hi</b>", Description.Format.HTML), details.description)
        assertEquals(listOf("music"), details.tags)
        assertEquals(listOf("Related"), details.relatedVideos.map { it.title })
    }

    private fun image(
        url: String,
        height: Int,
    ) = Image(url, height, if (height > 0) height * 16 / 9 else -1, ResolutionLevel.UNKNOWN)
}
