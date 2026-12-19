package com.hdg.simplepipe.core.player

import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.UploadDate
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MediaItemsTest {
    @Test
    fun queueEntriesKeepTheVideo() {
        val video =
            VideoItem(
                url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                title = "Title",
                type = VideoType.PAST_LIVE,
                durationSeconds = 212,
                uploaderName = "Uploader",
                uploaderUrl = "https://www.youtube.com/channel/UC1",
                thumbnailUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hq720.jpg",
                viewCount = 42,
                uploadDate = UploadDate(1_700_000_000_000, isApproximation = false, text = null),
                isShort = true,
                availability = Availability.PUBLIC,
            )

        val item = video.toMediaItem()

        assertEquals(video.url, item.mediaId)
        assertNull("Streams are resolved by the service", item.localConfiguration)
        assertEquals(212_000L, item.mediaMetadata.durationMs)
        assertEquals(video, item.toVideoItem())
        assertNull("No start asked for", item.requestedStartMs)
        assertEquals(90_000L, video.toMediaItem(startPositionMs = 90_000).requestedStartMs)
    }

    @Test
    fun unknownValuesStayUnknown() {
        val video =
            VideoItem(
                url = "https://www.youtube.com/watch?v=aaaaaaaaaaa",
                title = "Live",
                type = VideoType.LIVE,
                durationSeconds = null,
                uploaderName = null,
                uploaderUrl = null,
                thumbnailUrl = null,
                viewCount = null,
                uploadDate = null,
                isShort = false,
                availability = Availability.PUBLIC,
            )

        assertEquals(video, video.toMediaItem().toVideoItem())
    }
}
