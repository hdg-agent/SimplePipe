package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.model.YouTubeLink
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService.LinkType
import org.schabi.newpipe.extractor.exceptions.ParsingException
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

/**
 * Recognizes YouTube links: the ones other apps share or open with SimplePipe, the links of
 * descriptions and comments, and URLs pasted in the search field.
 *
 * NewPipe Extractor's link handlers decide what a URL points to, with all the forms YouTube
 * uses (`watch`, `youtu.be`, `shorts`, `live`, `embed`, `@handle`, `channel`, `c`, `user`,
 * `playlist`, mobile and music hosts). They read the URL only: no request is made, and
 * NewPipe Extractor does not need to be initialized.
 */
object YouTubeLinks {
    private val youtube = ServiceList.YouTube

    /**
     * The YouTube video, channel or playlist that [text] points to, or null when it holds no
     * YouTube link. [text] may be a bare URL or a message with a URL in it, as apps share them
     * ("Look at this https://youtu.be/…"); the first URL counts.
     *
     * The returned URL has the canonical form SimplePipe stores (`https://www.youtube.com/watch?v=…`
     * for a video), so that it matches the library's records. A video link that also names a
     * playlist (`watch?v=…&list=…`) is a video.
     */
    fun parse(text: String): YouTubeLink? {
        val url = firstUrl(text) ?: return null
        return try {
            when (youtube.getLinkTypeByUrl(url)) {
                LinkType.STREAM -> {
                    YouTubeLink.Video(youtube.streamLHFactory.fromUrl(url).url, startSeconds(url))
                }

                LinkType.CHANNEL -> {
                    YouTubeLink.Channel(youtube.channelLHFactory.fromUrl(url).url)
                }

                LinkType.PLAYLIST -> {
                    // NewPipe Extractor reads a video in a playlist (`watch?v=…&list=…`) as the
                    // playlist; the user shared the video, so the video wins.
                    videoInPlaylist(url)?.let { watch ->
                        YouTubeLink.Video(youtube.streamLHFactory.fromUrl(watch).url, startSeconds(url))
                    } ?: YouTubeLink.Playlist(youtube.playlistLHFactory.fromUrl(url).url)
                }

                else -> {
                    null
                }
            }
        } catch (_: ParsingException) {
            null
        } catch (_: RuntimeException) {
            // A malformed URL that the link handlers could not even split.
            null
        }
    }

    /** True when [query] is nothing but a YouTube link, e.g. a URL pasted in the search field. */
    fun isLinkOnly(query: String): Boolean {
        val trimmed = query.trim()
        return trimmed.isNotEmpty() && trimmed.none(Char::isWhitespace) && parse(trimmed) != null
    }

    /**
     * Seconds written as YouTube does in its `t` parameter: `123`, `123s` or `1h2m3s`; null
     * when [value] is none of these.
     */
    fun parseTime(value: String): Long? {
        value.toLongOrNull()?.let { return it.takeIf { seconds -> seconds >= 0 } }
        val match = TIME.matchEntire(value) ?: return null
        val (hours, minutes, seconds) = match.destructured
        if (hours.isEmpty() && minutes.isEmpty() && seconds.isEmpty()) return null
        return (hours.toLongOrNull() ?: 0) * SECONDS_PER_HOUR +
            (minutes.toLongOrNull() ?: 0) * SECONDS_PER_MINUTE +
            (seconds.toLongOrNull() ?: 0)
    }

    /** The first URL of [text], with the punctuation that often follows a URL in a sentence removed. */
    private fun firstUrl(text: String): String? {
        URL.find(text)?.let { return it.value.trimEnd(*TRAILING_PUNCTUATION) }
        // Some apps share "youtube.com/watch?v=…" without a scheme.
        return BARE_URL.find(text)?.let { "https://" + it.value.trimEnd(*TRAILING_PUNCTUATION) }
    }

    /** The watch URL of the `v` parameter of [url], if it has one. */
    private fun videoInPlaylist(url: String): String? {
        val uri =
            try {
                URI(url)
            } catch (_: URISyntaxException) {
                return null
            }
        return parameters(uri.rawQuery)["v"]?.takeIf(String::isNotBlank)?.let { "https://www.youtube.com/watch?v=$it" }
    }

    /** The start time of a video link: `t` (watch and youtu.be links), `start` (embeds) or `#t=`. */
    private fun startSeconds(url: String): Long? {
        val uri =
            try {
                URI(url)
            } catch (_: URISyntaxException) {
                return null
            }
        val parameters = parameters(uri.rawQuery) + parameters(uri.rawFragment)
        return (parameters["t"] ?: parameters["start"])?.let(::parseTime)?.takeIf { it > 0 }
    }

    private fun parameters(raw: String?): Map<String, String> =
        raw
            ?.split('&')
            ?.mapNotNull { pair ->
                val parts = pair.split('=', limit = 2)
                if (parts.size == 2) decode(parts[0]) to decode(parts[1]) else null
            }?.toMap()
            .orEmpty()

    // The Charset overload needs API 33; a malformed escape is kept as written.
    private fun decode(value: String): String =
        try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: IllegalArgumentException) {
            value
        }

    private val URL = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val BARE_URL =
        Regex("""(?:(?:www|m|music)\.)?(?:youtube\.com|youtu\.be|youtube-nocookie\.com)/\S+""", RegexOption.IGNORE_CASE)
    private val TRAILING_PUNCTUATION = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '>', '"', '\'')
    private val TIME = Regex("""(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?""")
    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 3_600L
}
