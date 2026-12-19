package com.hdg.simplepipe.feature.player

import com.hdg.simplepipe.core.extractor.YouTubeLinks
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

/**
 * The position, in seconds, that [link] jumps to in the video [videoUrl], or null when [link]
 * points anywhere else. YouTube writes the timestamps of descriptions and comments ("2:03") as
 * links to the same video with a `t` parameter: `watch?v=ID&t=123s`.
 */
internal fun timestampSeconds(
    link: String,
    videoUrl: String,
): Long? {
    val target = queryOf(link) ?: return null
    val current = queryOf(videoUrl) ?: return null
    val id = target["v"] ?: return null
    if (id != current["v"]) return null
    return target["t"]?.let(YouTubeLinks::parseTime)
}

private fun queryOf(url: String): Map<String, String>? {
    val uri =
        try {
            URI(url)
        } catch (_: URISyntaxException) {
            return null
        }
    val host = uri.host?.removePrefix("www.")?.removePrefix("m.") ?: return null
    if (host != "youtube.com" || uri.path != "/watch") return null
    return uri.rawQuery
        ?.split('&')
        ?.mapNotNull { pair ->
            val parts = pair.split('=', limit = 2)
            if (parts.size == 2) decode(parts[0]) to decode(parts[1]) else null
        }?.toMap()
        .orEmpty()
}

// The Charset overload needs API 33. A malformed escape ("%zz") is kept as written.
private fun decode(value: String): String =
    try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: IllegalArgumentException) {
        value
    }
