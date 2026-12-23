package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.CommentSort
import com.hdg.simplepipe.core.extractor.model.Comments
import com.hdg.simplepipe.core.extractor.model.Description
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PageCursor
import com.hdg.simplepipe.core.extractor.model.Playback
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResults
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class CachingYouTubeRepositoryTest {
    private val delegate = CountingRepository()
    private var now = 0L

    // A supervisor scope, as in production: a failed extraction must not cancel the others.
    private fun TestScope.repository() =
        CachingYouTubeRepository(
            delegate = delegate,
            scope =
                CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job)),
            clock = { now },
            ttlMillis = TTL,
            maxEntries = 2,
        )

    @Test
    fun concurrentCallsShareOneExtraction() =
        runTest {
            val repository = repository()
            delegate.gate = CompletableDeferred()
            val first = async { repository.video(URL_A) }
            val second = async { repository.video(URL_A) }
            runCurrent()
            delegate.gate!!.complete(Unit)

            assertSame(first.await(), second.await())
            assertEquals(1, delegate.calls.size)
        }

    @Test
    fun resultsExpireAfterTheTtl() =
        runTest {
            val repository = repository()
            repository.video(URL_A)
            now += TTL - 1
            repository.video(URL_A)
            assertEquals(1, delegate.calls.size)

            now += 1
            repository.video(URL_A)
            assertEquals(2, delegate.calls.size)
        }

    @Test
    fun failuresAreNotKept() =
        runTest {
            val repository = repository()
            delegate.failNext = true
            try {
                repository.video(URL_A)
                fail("Expected a network error")
            } catch (_: ExtractionException.Network) {
            }

            repository.video(URL_A)
            assertEquals(2, delegate.calls.size)
        }

    @Test
    fun theLeastRecentlyUsedEntryIsDroppedFirst() =
        runTest {
            val repository = repository()
            repository.video(URL_A)
            repository.video(URL_B)
            repository.video(URL_A)
            repository.video(URL_C) // Drops B, used least recently.

            repository.video(URL_A)
            repository.video(URL_B)
            assertEquals(listOf(URL_A, URL_B, URL_C, URL_B), delegate.calls)
        }

    @Test
    fun aForgottenVideoIsExtractedAgain() =
        runTest {
            val repository = repository()
            repository.video(URL_A)
            repository.video(URL_B)

            repository.forgetVideo(URL_A)

            repository.video(URL_A)
            repository.video(URL_B)
            assertEquals(listOf(URL_A, URL_B, URL_A), delegate.calls)
        }

    @Test
    fun channelsAreSharedWithoutEvictingVideos() =
        runTest {
            val repository = repository()
            repository.video(URL_A)

            repeat(2) { CHANNELS.forEach { repository.channel(it) } }

            repository.video(URL_A)
            assertEquals(CHANNELS, delegate.channelCalls)
            assertEquals(1, delegate.calls.size)
        }

    private class CountingRepository : YouTubeRepository {
        val calls = mutableListOf<String>()
        var gate: CompletableDeferred<Unit>? = null
        var failNext = false

        override suspend fun video(url: String): VideoDetails {
            calls += url
            gate?.await()
            if (failNext) {
                failNext = false
                throw ExtractionException.Network(IOException("offline"))
            }
            return details(url)
        }

        override suspend fun search(
            query: String,
            filter: SearchFilter,
        ): SearchResults = throw UnsupportedOperationException()

        override suspend fun searchSuggestions(query: String): List<String> = throw UnsupportedOperationException()

        val channelCalls = mutableListOf<String>()

        override suspend fun channel(url: String): ChannelDetails {
            channelCalls += url
            return ChannelDetails(
                url = url,
                name = url,
                avatarUrl = null,
                bannerUrl = null,
                description = null,
                subscriberCount = null,
                isVerified = false,
                videos = ListPage.EMPTY,
            )
        }

        override suspend fun channelFeed(url: String): List<VideoItem> = throw UnsupportedOperationException()

        override suspend fun comments(
            videoUrl: String,
            sort: CommentSort,
        ): Comments = throw UnsupportedOperationException()

        override suspend fun playlist(url: String): PlaylistDetails = throw UnsupportedOperationException()

        override suspend fun <T> nextPage(cursor: PageCursor<T>): ListPage<T> = throw UnsupportedOperationException()
    }

    private companion object {
        const val TTL = 1_000L
        const val URL_A = "https://www.youtube.com/watch?v=a"
        const val URL_B = "https://www.youtube.com/watch?v=b"
        const val URL_C = "https://www.youtube.com/watch?v=c"

        val CHANNELS = listOf("https://www.youtube.com/channel/UCa", "https://www.youtube.com/channel/UCb")

        fun details(url: String) =
            VideoDetails(
                item =
                    VideoItem(
                        url = url,
                        title = url,
                        type = VideoType.VIDEO,
                        durationSeconds = 1,
                        uploaderName = null,
                        uploaderUrl = null,
                        thumbnailUrl = null,
                        viewCount = null,
                        uploadDate = null,
                        isShort = false,
                        availability = Availability.PUBLIC,
                    ),
                description = Description("", Description.Format.PLAIN_TEXT),
                likeCount = null,
                uploaderAvatarUrl = null,
                uploaderSubscriberCount = null,
                isUploaderVerified = false,
                ageLimit = 0,
                category = null,
                tags = emptyList(),
                relatedVideos = emptyList(),
                playback = Playback(source = null, subtitles = emptyList()),
            )
    }
}
