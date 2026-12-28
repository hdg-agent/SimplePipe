package com.hdg.simplepipe.core.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.hdg.simplepipe.core.data.model.DownloadedMedia
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.PlaybackSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Turns a queue entry (media id = video URL) into a playable source: extracts the video, then
 * builds the Media3 source for the [PlaybackSource] that `core:extractor` chose (ADR 0008).
 */
@OptIn(UnstableApi::class)
internal class YouTubeSourceResolver(
    private val youtube: YouTubeRepository,
    dataSourceFactory: DataSource.Factory,
    private val parsingDispatcher: CoroutineDispatcher,
    /** The subtitle language chosen in the settings, translated to when a video lacks it. */
    private val subtitleLanguage: suspend () -> String?,
    /** The files of the video at a URL when it was downloaded, else null. */
    private val downloadedMedia: suspend (url: String) -> DownloadedMedia?,
) {
    private val dashFactory = DashMediaSource.Factory(dataSourceFactory)
    private val hlsFactory = HlsMediaSource.Factory(dataSourceFactory)
    private val progressiveFactory = ProgressiveMediaSource.Factory(dataSourceFactory)
    private val subtitleSources = SubtitleSources(dataSourceFactory)

    /**
     * The video's source, merged with its side-loaded subtitles (and translation) when it has
     * any. A downloaded video plays from its files, without any request to YouTube.
     */
    suspend fun resolve(mediaItem: MediaItem): MediaSource {
        downloadedMedia(mediaItem.mediaId)?.let { return localSource(mediaItem, it) }
        val playback = youtube.video(mediaItem.mediaId).playback
        val main = mainSource(mediaItem, playback.source, playback.problems)
        val subtitles = subtitleSources.create(playback.subtitles, translateTo = subtitleLanguage())
        return if (subtitles.isEmpty()) main else MergingMediaSource(main, *subtitles.toTypedArray())
    }

    private fun localSource(
        mediaItem: MediaItem,
        media: DownloadedMedia,
    ): MediaSource {
        val video =
            progressiveFactory.createMediaSource(mediaItem.buildUpon().setUri(Uri.fromFile(media.video)).build())
        val audio =
            media.audio?.let { progressiveFactory.createMediaSource(MediaItem.fromUri(Uri.fromFile(it))) }
        val others = listOfNotNull(audio) + subtitleSources.create(listOfNotNull(media.subtitles))
        return if (others.isEmpty()) video else MergingMediaSource(video, *others.toTypedArray())
    }

    private suspend fun mainSource(
        mediaItem: MediaItem,
        source: PlaybackSource?,
        problems: List<String>,
    ): MediaSource =
        when (source) {
            is PlaybackSource.Dash -> {
                // The manifest is written by SimplePipe with absolute URLs: no base URI needed.
                val manifest =
                    withContext(parsingDispatcher) {
                        DashManifestParser().parse(Uri.EMPTY, source.manifest.byteInputStream())
                    }
                dashFactory.createMediaSource(manifest, mediaItem)
            }

            is PlaybackSource.Hls -> {
                hlsFactory.createMediaSource(
                    mediaItem
                        .buildUpon()
                        .setUri(source.url)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .build(),
                )
            }

            is PlaybackSource.Progressive -> {
                progressiveFactory.createMediaSource(
                    mediaItem
                        .buildUpon()
                        .setUri(source.url)
                        .setMimeType(source.mimeType)
                        .build(),
                )
            }

            null -> {
                throw NoPlayableStreamException(mediaItem.mediaId, problems)
            }
        }
}

/**
 * YouTube offered no stream SimplePipe can play for the video at [url]; [problems] are the
 * extractor's reasons, if it gave any.
 */
class NoPlayableStreamException(
    val url: String,
    val problems: List<String> = emptyList(),
) : IOException(
        buildString {
            append("No playable stream for ").append(url)
            if (problems.isNotEmpty()) problems.joinTo(this, separator = "; ", prefix = ". ")
        },
    )
