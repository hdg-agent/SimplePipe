package com.hdg.simplepipe.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Disk cache of the audio and video bytes the player loaded (not a download: the system may
 * clear it, and nothing can be played from it offline). Seeking back, replaying and resuming a
 * video after its stream URLs expired read the bytes already loaded instead of loading them
 * again.
 *
 * One instance per process: [SimpleCache] locks its folder.
 */
@OptIn(UnstableApi::class)
internal fun createMediaCache(context: Context): Cache =
    SimpleCache(
        File(context.cacheDir, MEDIA_CACHE_FOLDER),
        LeastRecentlyUsedCacheEvictor(MEDIA_CACHE_BYTES),
        StandaloneDatabaseProvider(context),
    )

/**
 * The key of a YouTube stream in the cache, or null when its bytes must not be cached.
 *
 * Stream URLs carry an expiry date, a signature and the client's IP, so the same stream gets
 * a new URL at each extraction. The key keeps only what identifies the bytes: the video
 * (`id`), the format (`itag`), its audio track (`xtags`) and its version (`lmt`). Live streams
 * and anything else than `googlevideo.com/videoplayback` (manifests, live playlists that change
 * at each read, subtitles, thumbnails) are not cached.
 */
internal fun youTubeCacheKey(uri: Uri): String? {
    val host = uri.host ?: return null
    if (!host.endsWith(".googlevideo.com") || uri.path != "/videoplayback") return null
    if (uri.getQueryParameter("live") == "1" || uri.getQueryParameter("source") == "yt_live_broadcast") return null
    val id = uri.getQueryParameter("id") ?: return null
    val itag = uri.getQueryParameter("itag") ?: return null
    val xtags = uri.getQueryParameter("xtags").orEmpty()
    val lmt = uri.getQueryParameter("lmt").orEmpty()
    return "yt:$id:$itag:$xtags:$lmt"
}

/**
 * Reads YouTube streams through [cache] and everything else directly from [upstream], choosing
 * at each request with [youTubeCacheKey].
 */
@OptIn(UnstableApi::class)
internal class MediaCacheDataSourceFactory(
    cache: Cache,
    private val upstream: DataSource.Factory,
) : DataSource.Factory {
    private val cached =
        CacheDataSource
            .Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheKeyFactory { spec -> youTubeCacheKey(spec.uri) ?: spec.key ?: spec.uri.toString() }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    override fun createDataSource(): DataSource =
        RoutingDataSource(cached.createDataSource(), upstream.createDataSource())

    private class RoutingDataSource(
        private val cached: DataSource,
        private val direct: DataSource,
    ) : DataSource {
        private var current: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            cached.addTransferListener(transferListener)
            direct.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val source = if (youTubeCacheKey(dataSpec.uri) != null) cached else direct
            current = source
            return source.open(dataSpec)
        }

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int = checkNotNull(current) { "Not opened" }.read(buffer, offset, length)

        override fun getUri(): Uri? = current?.uri

        override fun getResponseHeaders(): Map<String, List<String>> = current?.responseHeaders.orEmpty()

        override fun close() {
            try {
                current?.close()
            } finally {
                current = null
            }
        }
    }
}

private const val MEDIA_CACHE_FOLDER = "media"

/** About an hour of 1080p video, or ten hours of audio. */
private const val MEDIA_CACHE_BYTES = 512L * 1024 * 1024
