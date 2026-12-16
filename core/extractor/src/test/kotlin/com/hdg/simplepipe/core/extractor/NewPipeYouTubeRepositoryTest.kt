package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.internal.newestCommentsToken
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.PlaybackSource
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResult
import com.hdg.simplepipe.core.extractor.model.VideoType
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.util.Random

/** Runs the repository against YouTube responses recorded by NewPipe Extractor's tests. */
class NewPipeYouTubeRepositoryTest {
    private val testScope = TestScope()
    private val repository = NewPipeYouTubeRepository(StandardTestDispatcher(testScope.testScheduler))

    @Test
    fun channelFeedReadsTheLatestUploadsFromRss() =
        runRecorded("feed-kurzgesagt") {
            val videos = repository.channelFeed("https://www.youtube.com/user/Kurzgesagt")

            assertEquals(15, videos.size)
            // Shorts come as /shorts/ URLs in RSS feeds; they are stored under their watch URL.
            assertTrue(videos.any { it.isShort })
            videos.forEach { video ->
                assertTrue(video.url, video.url.startsWith("https://www.youtube.com/watch?v="))
                assertTrue(video.title.isNotBlank())
                assertTrue(video.uploaderName.orEmpty().startsWith("Kurzgesagt"))
                assertNull("RSS feeds have no duration", video.durationSeconds)
                assertNotNull(video.uploadDate)
                assertFalse(video.uploadDate!!.isApproximation)
            }
        }

    @Test
    fun channelFeedOfATerminatedChannelIsUnavailable() =
        runRecorded("feed-terminated") {
            assertThrows<ExtractionException.Unavailable> {
                repository.channelFeed("https://www.youtube.com/channel/UCTGjY2I-ZUGnwVoWAGRd7XQ")
            }
        }

    @Test
    fun searchSuggestionsCompleteTheQuery() =
        runRecorded("suggestions-hello", Localization("de", "DE")) {
            val suggestions = repository.searchSuggestions("hello")

            assertTrue(suggestions.isNotEmpty())
        }

    @Test
    fun videoSearchReturnsVideosAndPaginates() =
        runRecorded("search-videos") {
            val results = repository.search("test", SearchFilter.VIDEOS)

            val videos =
                results.page.items
                    .filterIsInstance<SearchResult.Video>()
                    .map { it.item }
            assertTrue(videos.isNotEmpty())
            assertEquals(results.page.items.size, videos.size)
            val video = videos.first { it.type == VideoType.VIDEO }
            assertNotNull(video.durationSeconds)
            assertNotNull(video.uploaderUrl)
            assertNotNull(video.thumbnailUrl)

            val next = repository.nextPage(checkNotNull(results.page.next))
            assertTrue(next.items.isNotEmpty())
        }

    @Test
    fun channelSearchReturnsChannels() =
        runRecorded("search-channels") {
            val results = repository.search("test", SearchFilter.CHANNELS)

            val channels =
                results.page.items
                    .filterIsInstance<SearchResult.Channel>()
                    .map { it.item }
            assertEquals(results.page.items.size, channels.size)
            assertTrue(channels.all { it.url.startsWith("https://www.youtube.com/channel/") && it.name.isNotBlank() })
        }

    @Test
    fun channelHasItsHeaderAndFirstVideos() =
        runRecorded("channel-kurzgesagt") {
            val channel = repository.channel("https://www.youtube.com/channel/UCsXVk37bltHxD1rDPwtNM8Q")

            assertTrue(channel.name.startsWith("Kurzgesagt"))
            assertEquals("https://www.youtube.com/channel/UCsXVk37bltHxD1rDPwtNM8Q", channel.url)
            assertNotNull(channel.avatarUrl)
            assertNotNull(channel.bannerUrl)
            assertTrue(checkNotNull(channel.subscriberCount) > 1_000_000)
            assertTrue(channel.isVerified)
            assertTrue(channel.videos.items.isNotEmpty())
            assertTrue(channel.videos.items.all { it.url.startsWith("https://www.youtube.com/watch?v=") })
            assertNotNull(channel.videos.next)
        }

    @Test
    fun playlistHasItsHeaderAndVideos() =
        runRecorded("playlist-short") {
            val playlist =
                repository.playlist(
                    "https://www.youtube.com/playlist?list=PLXJg25X-OulsVsnvZ7RVtSDW-id9_RzAO",
                )

            assertEquals("https://www.youtube.com/playlist?list=PLXJg25X-OulsVsnvZ7RVtSDW-id9_RzAO", playlist.url)
            assertTrue(playlist.name.isNotBlank())
            assertNotNull(playlist.thumbnailUrl)
            assertTrue(playlist.videos.items.isNotEmpty())
            assertTrue(playlist.videos.items.all { it.url.startsWith("https://www.youtube.com/watch?v=") })
            assertTrue(checkNotNull(playlist.videoCount) >= playlist.videos.items.size)
            assertNull("A short playlist fits in one page", playlist.videos.next)
        }

    @Test
    fun missingPlaylistIsUnavailable() =
        runRecorded("playlist-unavailable") {
            assertThrows<ExtractionException.Unavailable> {
                repository.playlist("https://www.youtube.com/playlist?list=PL11111111111111111111111111111111")
            }
        }

    @Test
    fun videoIsPlayedFromADashManifestOfItsAdaptiveStreams() =
        runRecorded("video-unlisted") {
            val video = repository.video("https://www.youtube.com/watch?v=udsB8KnIJTg")

            val source = video.playback.source as PlaybackSource.Dash
            val itags = Regex("""<Representation id="(\d+)"""").findAll(source.manifest).map { it.groupValues[1] }
            assertEquals(setOf("299", "298", "134", "243", "160", "139", "140", "251"), itags.toSet())
            assertTrue(source.manifest.contains("mediaPresentationDuration=\"PT2488."))
            assertTrue(source.manifest.contains("c=VISIONOS"))
        }

    @Test
    fun videoWithSeveralLanguagesHasOneAudioSetPerLanguage() =
        runRecorded("video-audio-tracks") {
            val video = repository.video("https://www.youtube.com/watch?v=kX3nB4PpJko")

            val manifest = (video.playback.source as PlaybackSource.Dash).manifest
            val audioSets = Regex("""<AdaptationSet[^>]*contentType="audio"[^>]*>""").findAll(manifest).toList()
            // 26 languages, each in MP4 and WebM.
            assertEquals(52, audioSets.size)
            assertTrue(audioSets.any { "lang=\"fr\"" in it.value })
            assertTrue(Regex("""lang="en"[^>]*><Role [^>]*value="main"""").containsMatchIn(manifest))
            assertTrue(video.playback.subtitles.isNotEmpty())
            assertTrue(video.playback.subtitles.all { it.mimeType == "application/ttml+xml" })
        }

    @Test
    fun liveStreamIsPlayedFromItsHlsPlaylist() =
        runRecorded("video-live") {
            val video = repository.video("https://www.youtube.com/watch?v=rFZHOHl-L8A")

            assertEquals(VideoType.LIVE, video.item.type)
            val source = video.playback.source as PlaybackSource.Hls
            assertTrue(source.isLive)
            assertTrue(source.url.startsWith("https://manifest.googlevideo.com/"))
            assertTrue(video.playback.subtitles.isEmpty())
        }

    @Test
    fun commentsComeWithTheirRepliesAndPaginate() =
        runRecorded("comments-replies") {
            val comments = repository.comments("https://www.youtube.com/watch?v=xaQJbozY_Is")

            assertFalse(comments.isDisabled)
            assertTrue(checkNotNull(comments.count) > 18_800)
            assertNotNull(comments.page.next)
            val pinned = comments.page.items.first()
            assertTrue(pinned.isPinned)
            assertTrue(pinned.id.isNotBlank())
            assertTrue(pinned.authorName.isNotBlank())
            assertNotNull(pinned.authorUrl)
            assertNotNull(pinned.authorAvatarUrl)
            assertNotNull(pinned.uploadDate)
            assertTrue(checkNotNull(pinned.replyCount) > 300)
            comments.page.items.forEach { assertTrue(it.text.text.isNotBlank()) }

            val replies = repository.nextPage(checkNotNull(pinned.replies))
            assertEquals(
                "First",
                replies.items
                    .first()
                    .text.text,
            )
        }

    @Test
    fun rejectsAUrlOfTheWrongKind() =
        runRecorded("feed-kurzgesagt") {
            assertThrows<ExtractionException.UnsupportedUrl> {
                repository.video("https://www.youtube.com/user/Kurzgesagt")
            }
            assertThrows<ExtractionException.UnsupportedUrl> {
                repository.channel("https://example.com/channel/x")
            }
            assertThrows<ExtractionException.UnsupportedUrl> {
                repository.comments("https://www.youtube.com/user/Kurzgesagt")
            }
            assertThrows<ExtractionException.UnsupportedUrl> {
                repository.playlist("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
            }
        }

    /**
     * Sets NewPipe Extractor up as its own tests do, so that it sends exactly the recorded
     * requests: same localization, consent state, client version and random numbers.
     */
    @Test
    fun theNewestCommentsTokenComesFromTheSortMenu() =
        runRecorded("comments-replies") {
            // The same request as the extractor's first one; the second menu entry is "Newest".
            assertEquals(
                "Eg0SC3hhUUpib3pZX0lzGAYyOyIUIgt4YVFKYm96WV9JczABeALwAwEwAUIhZW5nYWdlbWVudC1wYW5lbC1jb21tZW50cy1zZWN0aW9u",
                newestCommentsToken("xaQJbozY_Is"),
            )
        }

    private fun runRecorded(
        case: String,
        localization: Localization = Localization.DEFAULT,
        block: suspend TestScope.() -> Unit,
    ) {
        YoutubeParsingHelper.setConsentAccepted(false)
        YoutubeParsingHelper.resetClientVersion()
        YoutubeParsingHelper.setNumberGenerator(Random(1))
        YoutubeJavaScriptPlayerManager.clearAllCaches()
        NewPipe.init(RecordedDownloader(case), localization)
        testScope.runTest(testBody = block)
    }

    private suspend inline fun <reified T : Throwable> assertThrows(crossinline block: suspend () -> Unit) {
        try {
            block()
        } catch (expected: Throwable) {
            if (expected is T) return
            throw expected
        }
        fail("Expected ${T::class.simpleName}")
    }
}
