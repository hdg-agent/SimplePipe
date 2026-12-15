package com.hdg.simplepipe.feature.player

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
    return target["t"]?.let(::parseTime)
}

/** `123`, `123s` or `1h2m3s`. */
private fun parseTime(value: String): Long? {
    value.toLongOrNull()?.let { return it.takeIf { seconds -> seconds >= 0 } }
    val match = TIME.matchEntire(value) ?: return null
    val (hours, minutes, seconds) = match.destructured
    if (hours.isEmpty() && minutes.isEmpty() && seconds.isEmpty()) return null
    return (hours.toLongOrNull() ?: 0) * SECONDS_PER_HOUR +
        (minutes.toLongOrNull() ?: 0) * SECONDS_PER_MINUTE +
        (seconds.toLongOrNull() ?: 0)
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

// The Charset overload needs API 33.
private fun decode(value: String): String = URLDecoder.decode(value, "UTF-8")

private val TIME = Regex("""(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?""")
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
