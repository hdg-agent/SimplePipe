package com.hdg.simplepipe.core.extractor.model

/** Kind of YouTube video, with the name NewPipe stores in its database (`streams.stream_type`). */
enum class VideoType(
    val newPipeName: String,
) {
    VIDEO("VIDEO_STREAM"),
    LIVE("LIVE_STREAM"),

    /** A live stream that has ended and can be replayed. */
    PAST_LIVE("POST_LIVE_STREAM"),
}

/** Who can watch a video. */
enum class Availability {
    PUBLIC,
    MEMBERS_ONLY,
    PAID,
    UPCOMING,
}

/**
 * Upload date as YouTube shows it.
 *
 * @property epochMillis the parsed date.
 * @property isApproximation true when YouTube only gave a relative date ("3 weeks ago").
 * @property text the date as YouTube wrote it, if any.
 */
data class UploadDate(
    val epochMillis: Long,
    val isApproximation: Boolean,
    val text: String?,
)

/** A video in a list: search result, channel tab, subscription feed or related videos. */
data class VideoItem(
    val url: String,
    val title: String,
    val type: VideoType,
    /** Null when unknown, e.g. in channel RSS feeds or for live streams. */
    val durationSeconds: Long?,
    val uploaderName: String?,
    val uploaderUrl: String?,
    val thumbnailUrl: String?,
    val viewCount: Long?,
    val uploadDate: UploadDate?,
    val isShort: Boolean,
    val availability: Availability,
)

data class ChannelItem(
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val description: String?,
    val subscriberCount: Long?,
    val videoCount: Long?,
    val isVerified: Boolean,
)

data class PlaylistItem(
    val url: String,
    val name: String,
    val thumbnailUrl: String?,
    val uploaderName: String?,
    val uploaderUrl: String?,
    val videoCount: Long?,
)

/** One search result: a video, a channel or a playlist. */
sealed interface SearchResult {
    data class Video(
        val item: VideoItem,
    ) : SearchResult

    data class Channel(
        val item: ChannelItem,
    ) : SearchResult

    data class Playlist(
        val item: PlaylistItem,
    ) : SearchResult
}

enum class SearchFilter {
    ALL,
    VIDEOS,
    CHANNELS,
    PLAYLISTS,
}

/**
 * First page of search results.
 *
 * @property suggestion a better query proposed by YouTube, if any.
 * @property isCorrected true when YouTube already searched for [suggestion] instead.
 */
data class SearchResults(
    val query: String,
    val page: ListPage<SearchResult>,
    val suggestion: String?,
    val isCorrected: Boolean,
)

data class ChannelDetails(
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val description: String?,
    val subscriberCount: Long?,
    val isVerified: Boolean,
    /** First page of the channel's Videos tab; empty when the channel has none. */
    val videos: ListPage<VideoItem>,
)

/** Text of a video description, in the format YouTube provided. */
data class Description(
    val text: String,
    val format: Format,
) {
    enum class Format {
        HTML,
        MARKDOWN,
        PLAIN_TEXT,
    }
}

data class VideoDetails(
    val item: VideoItem,
    val description: Description,
    val likeCount: Long?,
    val uploaderAvatarUrl: String?,
    val uploaderSubscriberCount: Long?,
    val isUploaderVerified: Boolean,
    val ageLimit: Int,
    val category: String?,
    val tags: List<String>,
    /** Related videos only; related playlists and channels are left out. */
    val relatedVideos: List<VideoItem>,
    val playback: Playback,
)

/** A YouTube playlist and the first page of its videos. */
data class PlaylistDetails(
    val url: String,
    val name: String,
    val thumbnailUrl: String?,
    val uploaderName: String?,
    val uploaderUrl: String?,
    /** Number of videos YouTube reports, or null when unknown. */
    val videoCount: Long?,
    val videos: ListPage<VideoItem>,
)
