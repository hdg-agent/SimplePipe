package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.CommentSort
import com.hdg.simplepipe.core.extractor.model.Comments
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PageCursor
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResults
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem

/**
 * Read access to YouTube. Every function runs off the main thread and throws
 * [ExtractionException] when YouTube cannot be read.
 */
interface YouTubeRepository {
    suspend fun search(
        query: String,
        filter: SearchFilter = SearchFilter.ALL,
    ): SearchResults

    /** Query completions, as YouTube's search box proposes them. */
    suspend fun searchSuggestions(query: String): List<String>

    /** Channel header and the first page of its Videos tab. */
    suspend fun channel(url: String): ChannelDetails

    /**
     * Latest uploads of a channel from its RSS feed: one small request, but at most 15 videos
     * and no durations. Meant for refreshing many subscriptions.
     */
    suspend fun channelFeed(url: String): List<VideoItem>

    suspend fun video(url: String): VideoDetails

    /**
     * Makes the next [video] call for [url] read YouTube again. For stream URLs that stopped
     * working: they expire, and are tied to the IP address that extracted them.
     */
    suspend fun forgetVideo(url: String) = Unit

    /**
     * First page of a video's comments, in [sort] order. Live streams have a live chat instead:
     * no comments. With [CommentSort.NEWEST], [Comments.count] may be null.
     */
    suspend fun comments(
        videoUrl: String,
        sort: CommentSort = CommentSort.TOP,
    ): Comments

    /** Playlist header and the first page of its videos. */
    suspend fun playlist(url: String): PlaylistDetails

    /** Loads the page after the one that returned [cursor]. */
    suspend fun <T> nextPage(cursor: PageCursor<T>): ListPage<T>
}
