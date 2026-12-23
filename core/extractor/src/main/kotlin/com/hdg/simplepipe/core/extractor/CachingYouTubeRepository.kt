package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.internal.SharedCache
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import kotlinx.coroutines.CoroutineScope

/**
 * Shares [video], [channel] and [playlist] results for [ttlMillis] (see [SharedCache]).
 *
 * Opening a video extracts it twice at the same moment, once for the player and once for the
 * details panel; extraction takes several requests, so both callers share one. Coming back to a
 * channel or a playlist just closed shows it at once.
 *
 * Stream URLs expire hours after extraction, far beyond [ttlMillis], but stop working at once
 * when the device changes network: [forgetVideo] then drops them.
 */
internal class CachingYouTubeRepository(
    private val delegate: YouTubeRepository,
    scope: CoroutineScope,
    clock: () -> Long = System::currentTimeMillis,
    ttlMillis: Long = DEFAULT_TTL_MILLIS,
    maxEntries: Int = DEFAULT_MAX_ENTRIES,
) : YouTubeRepository by delegate {
    private val videos = SharedCache<VideoDetails>(scope, clock, ttlMillis, maxEntries)
    private val channels = SharedCache<ChannelDetails>(scope, clock, ttlMillis, maxEntries)
    private val playlists = SharedCache<PlaylistDetails>(scope, clock, ttlMillis, maxEntries)

    override suspend fun video(url: String): VideoDetails = videos.get(url) { delegate.video(url) }

    override suspend fun forgetVideo(url: String) = videos.remove(url)

    override suspend fun channel(url: String): ChannelDetails = channels.get(url) { delegate.channel(url) }

    override suspend fun playlist(url: String): PlaylistDetails = playlists.get(url) { delegate.playlist(url) }

    private companion object {
        const val DEFAULT_TTL_MILLIS = 5 * 60_000L
        const val DEFAULT_MAX_ENTRIES = 8
    }
}
