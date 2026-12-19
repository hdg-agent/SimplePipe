package com.hdg.simplepipe.core.extractor.model

/** What a YouTube link points to, as [com.hdg.simplepipe.core.extractor.YouTubeLinks] reads it. */
sealed interface YouTubeLink {
    /** The link's canonical URL. */
    val url: String

    /** A video, and the time the link starts it at, if any. */
    data class Video(
        override val url: String,
        val startSeconds: Long?,
    ) : YouTubeLink

    data class Channel(
        override val url: String,
    ) : YouTubeLink

    data class Playlist(
        override val url: String,
    ) : YouTubeLink
}
