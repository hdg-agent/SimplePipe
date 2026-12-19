package com.hdg.simplepipe.core.data

import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.CommentSort
import com.hdg.simplepipe.core.extractor.model.Comments
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PageCursor
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResults
import com.hdg.simplepipe.core.extractor.model.UploadDate
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType

/** In-memory YouTube: channels with paginated Videos tabs and RSS feeds, and call counters. */
class FakeYouTubeRepository : YouTubeRepository {
    private val channels = mutableMapOf<String, ChannelDetails>()
    private val feeds = mutableMapOf<String, List<VideoItem>>()
    private val pages = mutableMapOf<PageCursor<*>, ListPage<*>>()
    val failing = mutableSetOf<String>()

    /** Channels for which YouTube answers with a rate limit. */
    val rateLimited = mutableSetOf<String>()
    val channelCalls = mutableListOf<String>()
    val feedCalls = mutableListOf<String>()
    var pageCalls = 0
    val searchCalls = mutableListOf<String>()

    /** Registers a channel whose Videos tab is split into [videoPages]. */
    fun addChannel(
        url: String,
        name: String,
        videoPages: List<List<VideoItem>>,
        rss: List<VideoItem> = videoPages.flatten().take(RSS_SIZE),
    ) {
        channels[url] =
            ChannelDetails(
                url = url,
                name = name,
                avatarUrl = "$url/avatar.jpg",
                bannerUrl = null,
                description = null,
                subscriberCount = 1_000,
                isVerified = false,
                videos = pagesOf(videoPages),
            )
        feeds[url] = rss
    }

    private fun pagesOf(videoPages: List<List<VideoItem>>): ListPage<VideoItem> {
        if (videoPages.isEmpty()) return ListPage(emptyList(), null)
        val rest = videoPages.drop(1)
        val next = if (rest.isEmpty()) null else PageCursor<VideoItem> { error("Loaded through nextPage") }
        if (next != null) pages[next] = pagesOf(rest)
        return ListPage(videoPages.first(), next)
    }

    override suspend fun channel(url: String): ChannelDetails {
        channelCalls += url
        if (url in failing) throw ExtractionException.Network(java.io.IOException("offline"))
        if (url in rateLimited) throw ExtractionException.BlockedByYouTube(IllegalStateException("429"))
        return channels[url] ?: throw ExtractionException.Unavailable(IllegalStateException(url))
    }

    override suspend fun channelFeed(url: String): List<VideoItem> {
        feedCalls += url
        if (url in failing) throw ExtractionException.Network(java.io.IOException("offline"))
        if (url in rateLimited) throw ExtractionException.BlockedByYouTube(IllegalStateException("429"))
        return feeds[url] ?: throw ExtractionException.Unavailable(IllegalStateException(url))
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T> nextPage(cursor: PageCursor<T>): ListPage<T> {
        pageCalls++
        return pages.getValue(cursor) as ListPage<T>
    }

    override suspend fun searchSuggestions(query: String): List<String> = throw UnsupportedOperationException()

    override suspend fun video(url: String): VideoDetails = throw UnsupportedOperationException()

    override suspend fun comments(
        videoUrl: String,
        sort: CommentSort,
    ): Comments = throw UnsupportedOperationException()

    override suspend fun playlist(url: String): PlaylistDetails = throw UnsupportedOperationException()

    override suspend fun search(
        query: String,
        filter: SearchFilter,
    ): SearchResults {
        searchCalls += query
        return SearchResults(query = query, page = ListPage.EMPTY, suggestion = null, isCorrected = false)
    }

    companion object {
        const val RSS_SIZE = 15

        fun video(
            id: String,
            uploadedAt: Long,
            durationSeconds: Long? = 60,
            isShort: Boolean = false,
            approximateDate: Boolean = false,
        ) = VideoItem(
            url = "https://www.youtube.com/watch?v=$id",
            title = "Video $id",
            type = VideoType.VIDEO,
            durationSeconds = durationSeconds,
            uploaderName = null,
            uploaderUrl = null,
            thumbnailUrl = null,
            viewCount = null,
            uploadDate = UploadDate(uploadedAt, approximateDate, null),
            isShort = isShort,
            availability = Availability.PUBLIC,
        )
    }
}
