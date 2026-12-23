package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.internal.largestUrl
import com.hdg.simplepipe.core.extractor.internal.newestCommentsToken
import com.hdg.simplepipe.core.extractor.internal.preferredUrl
import com.hdg.simplepipe.core.extractor.internal.toComment
import com.hdg.simplepipe.core.extractor.internal.toExtractionException
import com.hdg.simplepipe.core.extractor.internal.toSearchResult
import com.hdg.simplepipe.core.extractor.internal.toVideoDetails
import com.hdg.simplepipe.core.extractor.internal.toVideoItem
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.Comment
import com.hdg.simplepipe.core.extractor.model.CommentSort
import com.hdg.simplepipe.core.extractor.model.Comments
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PageCursor
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResult
import com.hdg.simplepipe.core.extractor.model.SearchResults
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService.LinkType
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/**
 * [YouTubeRepository] backed by NewPipe Extractor. NewPipe Extractor must be initialized first
 * (see [NewPipeExtractorSetup]); its calls are blocking and run on [ioDispatcher].
 */
internal class NewPipeYouTubeRepository(
    private val ioDispatcher: CoroutineDispatcher,
) : YouTubeRepository {
    private val youtube = ServiceList.YouTube

    override suspend fun search(
        query: String,
        filter: SearchFilter,
    ): SearchResults =
        extract {
            val handler = youtube.searchQHFactory.fromQuery(query, listOf(filter.contentFilter), "")
            val info = SearchInfo.getInfo(youtube, handler)
            SearchResults(
                query = query,
                page = searchPage(handler, info.relatedItems, info.nextPage),
                suggestion = info.searchSuggestion?.takeIf(String::isNotBlank),
                isCorrected = info.isCorrectedSearch,
            )
        }

    override suspend fun searchSuggestions(query: String): List<String> =
        extract { youtube.suggestionExtractor.suggestionList(query) }

    override suspend fun channel(url: String): ChannelDetails =
        extract {
            requireLinkType(url, LinkType.CHANNEL)
            val info = ChannelInfo.getInfo(youtube, url)
            val videosTab = info.tabs.firstOrNull { ChannelTabs.VIDEOS in it.contentFilters }
            ChannelDetails(
                url = info.url,
                name = info.name,
                avatarUrl = info.avatars.preferredUrl(CHANNEL_AVATAR_MIN_HEIGHT),
                bannerUrl = info.banners.largestUrl(),
                description = info.description?.takeIf(String::isNotBlank),
                subscriberCount = info.subscriberCount.takeIf { it >= 0 },
                isVerified = info.isVerified,
                videos = videosTab?.let(::channelTabFirstPage) ?: ListPage.EMPTY,
            )
        }

    override suspend fun channelFeed(url: String): List<VideoItem> =
        extract {
            requireLinkType(url, LinkType.CHANNEL)
            val extractor = youtube.getFeedExtractor(url)
            extractor.fetchPage()
            extractor.initialPage.items.map { it.toVideoItem() }
        }

    override suspend fun video(url: String): VideoDetails =
        extract {
            requireLinkType(url, LinkType.STREAM)
            StreamInfo.getInfo(youtube, url).toVideoDetails()
        }

    override suspend fun comments(
        videoUrl: String,
        sort: CommentSort,
    ): Comments =
        extract {
            requireLinkType(videoUrl, LinkType.STREAM)
            if (sort == CommentSort.NEWEST) {
                val videoId = youtube.streamLHFactory.getId(videoUrl)
                // Without a sort menu (comments off, live chat), the usual extraction says why.
                newestCommentsToken(videoId)?.let { token ->
                    return@extract Comments(
                        count = null,
                        isDisabled = false,
                        page = loadComments(videoUrl, Page(videoUrl, token)),
                    )
                }
            }
            val info = CommentsInfo.getInfo(youtube, videoUrl)
            Comments(
                count = info.commentsCount.toLong().takeIf { it >= 0 },
                // A live stream has a live chat instead, which SimplePipe does not show.
                isDisabled = info.isCommentsDisabled || info.isLiveChat,
                page = commentsPage(info.url, info.relatedItems, info.nextPage),
            )
        }

    override suspend fun playlist(url: String): PlaylistDetails =
        extract {
            requireLinkType(url, LinkType.PLAYLIST)
            val info = PlaylistInfo.getInfo(youtube, url)
            PlaylistDetails(
                url = info.url,
                name = info.name,
                thumbnailUrl = info.thumbnails.preferredUrl(PLAYLIST_THUMBNAIL_MIN_HEIGHT),
                uploaderName = info.uploaderName?.takeIf(String::isNotBlank),
                uploaderUrl = info.uploaderUrl?.takeIf(String::isNotBlank),
                videoCount = info.streamCount.takeIf { it >= 0 },
                videos = playlistPage(info.url, info.relatedItems, info.nextPage),
            )
        }

    override suspend fun <T> nextPage(cursor: PageCursor<T>): ListPage<T> = extract { cursor.load() }

    private fun searchPage(
        handler: SearchQueryHandler,
        items: List<InfoItem>,
        next: Page?,
    ): ListPage<SearchResult> =
        ListPage(
            items = items.mapNotNull { it.toSearchResult() },
            next =
                next.ifHasNext { page ->
                    PageCursor {
                        val more = SearchInfo.getMoreItems(youtube, handler, page)
                        searchPage(handler, more.items, more.nextPage)
                    }
                },
        )

    private fun channelTabFirstPage(tab: ListLinkHandler): ListPage<VideoItem> {
        val info = ChannelTabInfo.getInfo(youtube, tab)
        return channelTabPage(tab, info.relatedItems, info.nextPage)
    }

    private fun channelTabPage(
        tab: ListLinkHandler,
        items: List<InfoItem>,
        next: Page?,
    ): ListPage<VideoItem> =
        ListPage(
            items = items.filterIsInstance<StreamInfoItem>().map { it.toVideoItem() },
            next =
                next.ifHasNext { page ->
                    PageCursor {
                        val more: InfoItemsPage<InfoItem> = ChannelTabInfo.getMoreItems(youtube, tab, page)
                        channelTabPage(tab, more.items, more.nextPage)
                    }
                },
        )

    private fun playlistPage(
        url: String,
        items: List<StreamInfoItem>,
        next: Page?,
    ): ListPage<VideoItem> =
        ListPage(
            items = items.map { it.toVideoItem() },
            next =
                next.ifHasNext { page ->
                    PageCursor {
                        val more = PlaylistInfo.getMoreItems(youtube, url, page)
                        playlistPage(url, more.items, more.nextPage)
                    }
                },
        )

    /** Comments and replies share one paginated endpoint; a reply page is just another page. */
    private fun commentsPage(
        videoUrl: String,
        items: List<CommentsInfoItem>,
        next: Page?,
    ): ListPage<Comment> =
        ListPage(
            items =
                items.map { item ->
                    item.toComment(
                        replies =
                            item.replies.ifHasNext { page ->
                                PageCursor { loadComments(videoUrl, page) }
                            },
                    )
                },
            next = next.ifHasNext { page -> PageCursor { loadComments(videoUrl, page) } },
        )

    private fun loadComments(
        videoUrl: String,
        page: Page,
    ): ListPage<Comment> {
        val more = CommentsInfo.getMoreItems(youtube, videoUrl, page)
        return commentsPage(videoUrl, more.items, more.nextPage)
    }

    private fun requireLinkType(
        url: String,
        expected: LinkType,
    ) {
        if (youtube.getLinkTypeByUrl(url) != expected) throw ExtractionException.UnsupportedUrl(url)
    }

    /**
     * Runs the blocking [block]. Cancelling the caller interrupts it, so that leaving a screen or
     * typing another query stops its requests instead of letting them all complete.
     */
    private suspend fun <T> extract(block: () -> T): T =
        try {
            runInterruptible(ioDispatcher) { block() }
        } catch (exception: Exception) {
            // Interrupted requests fail with an IOException: a cancellation, not a network error.
            currentCoroutineContext().ensureActive()
            throw exception.toExtractionException()
        }

    private companion object {
        const val CHANNEL_AVATAR_MIN_HEIGHT = 176
        const val PLAYLIST_THUMBNAIL_MIN_HEIGHT = 180

        val SearchFilter.contentFilter: String
            get() =
                when (this) {
                    SearchFilter.ALL -> YoutubeSearchQueryHandlerFactory.ALL
                    SearchFilter.VIDEOS -> YoutubeSearchQueryHandlerFactory.VIDEOS
                    SearchFilter.CHANNELS -> YoutubeSearchQueryHandlerFactory.CHANNELS
                    SearchFilter.PLAYLISTS -> YoutubeSearchQueryHandlerFactory.PLAYLISTS
                }

        inline fun <T> Page?.ifHasNext(block: (Page) -> T): T? =
            if (this != null &&
                Page.isValid(this)
            ) {
                block(this)
            } else {
                null
            }
    }
}
