package com.hdg.simplepipe.core.player.download

import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.dash.manifest.Representation
import com.hdg.simplepipe.core.data.DownloadRepository
import com.hdg.simplepipe.core.data.model.DownloadError
import com.hdg.simplepipe.core.data.model.PendingDownload
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.languageMatches
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.PlaybackSource
import com.hdg.simplepipe.core.extractor.model.SubtitleTrack
import com.hdg.simplepipe.core.player.withTranslation
import com.hdg.simplepipe.core.player.youTubeCacheKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.io.IOException

/**
 * Downloads one video: extracts it, chooses a video and an audio stream, and saves their files
 * with the subtitles in the user's language. What is already on disk is kept, so an interrupted
 * download goes on where it stopped.
 */
@OptIn(UnstableApi::class)
internal class VideoDownloader(
    private val youtube: YouTubeRepository,
    private val repository: DownloadRepository,
    /** Its requests must look like those of YouTube's clients (`YouTubeStreamingInterceptor`). */
    client: OkHttpClient,
    private val settings: suspend () -> Settings,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val files = RangeDownloader(client, ioDispatcher)

    /**
     * Downloads [pending] and stores the outcome, success or failure. [onProgress] receives the
     * bytes on disk and the total when known, about once a second.
     */
    suspend fun download(
        pending: PendingDownload,
        onProgress: suspend (bytes: Long, total: Long?) -> Unit,
    ) {
        var failures = 0
        while (true) {
            val progress = Progress(pending.videoId, onProgress)
            try {
                downloadOnce(pending, progress)
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: DeletedException) {
                repository.deleteFiles(pending.videoId)
                return
            } catch (exception: Exception) {
                Log.w(LOG_TAG, "Download failed: ${pending.url}", exception)
                val error = exception.toDownloadError(pending.folder)
                // Only failures in a row count: a long download may lose its connection often.
                failures = if (progress.advanced) 1 else failures + 1
                if (error != DownloadError.NETWORK || failures > RETRY_DELAYS_MS.size) {
                    repository.fail(pending.videoId, error)
                    return
                }
                // Stream URLs expire, and are refused after a change of network: get new ones.
                youtube.forgetVideo(pending.url)
                delay(RETRY_DELAYS_MS[failures - 1])
            }
        }
    }

    private suspend fun downloadOnce(
        pending: PendingDownload,
        progress: Progress,
    ) {
        val current = settings()
        val playback = youtube.video(pending.url).playback
        val streams = streams(playback.source, current.downloadHeight)
        progress.height = streams.height
        val parts =
            listOfNotNull(
                streams.video to DownloadRepository.VIDEO_FILE,
                streams.audio?.let { it to DownloadRepository.AUDIO_FILE },
            )
        withContext(ioDispatcher) {
            pending.folder.mkdirs()
            parts.forEach { (url, name) -> discardOtherStream(pending.folder, url, name) }
        }
        progress.start(pending.folder, parts)
        parts.forEach { (url, name) ->
            files.download(url, pending.folder.resolve(name)) { bytes, total -> progress.update(name, bytes, total) }
        }
        val subtitles = current.subtitleLanguage?.let { saveSubtitles(playback.subtitles, it, pending.folder) }
        if (!repository.complete(pending.videoId, subtitles)) throw DeletedException()
    }

    private suspend fun streams(
        source: PlaybackSource?,
        maxHeight: Int?,
    ): Streams =
        when (source) {
            is PlaybackSource.Dash -> {
                val representations =
                    withContext(ioDispatcher) {
                        DashManifestParser()
                            .parse(Uri.EMPTY, source.manifest.byteInputStream())
                            .getPeriod(0)
                            .adaptationSets
                            .flatMap { it.representations }
                    }
                val (videos, audios) = representations.partition { it.format.height > 0 }
                val video = chooseVideo(videos.map { it.format }, maxHeight)
                val audio = chooseAudio(audios.map { it.format })
                if (video == null) {
                    // Audio only: nothing to show, but the player handles it as a video.
                    Streams(audios.urlOf(audio) ?: throw UnsupportedVideoException(), audio = null, height = null)
                } else {
                    Streams(checkNotNull(videos.urlOf(video)), audios.urlOf(audio), video.quality)
                }
            }

            is PlaybackSource.Progressive -> {
                Streams(source.url, audio = null, height = null)
            }

            // Hundreds of segments behind playlists that change: not worth a second downloader.
            is PlaybackSource.Hls, null -> {
                throw UnsupportedVideoException()
            }
        }

    private fun List<Representation>.urlOf(format: Format?): String? =
        firstOrNull { it.format === format }?.baseUrls?.firstOrNull()?.url

    /**
     * Deletes the file [name] when it holds the beginning of another stream than [url]: YouTube
     * may offer other formats than at the last attempt, or the user may have changed the quality.
     */
    private fun discardOtherStream(
        folder: File,
        url: String,
        name: String,
    ) {
        val key = youTubeCacheKey(url.toUri()) ?: url
        val keyFile = folder.resolve("$name$KEY_SUFFIX")
        if (keyFile.isFile && keyFile.readText() == key) return
        folder.resolve(name).delete()
        keyFile.writeText(key)
    }

    /**
     * Saves the subtitles in [language], translated by YouTube if needed. The video is worth
     * keeping without them: returns null when there are none or they cannot be read.
     */
    private suspend fun saveSubtitles(
        tracks: List<SubtitleTrack>,
        language: String,
        folder: File,
    ): SubtitleTrack? {
        val track =
            tracks
                .withTranslation(language)
                .map { (track, _) -> track }
                .filter { languageMatches(it.languageTag, language) }
                .minByOrNull { it.isAutoGenerated } ?: return null
        val file = folder.resolve(DownloadRepository.SUBTITLES_FILE)
        return try {
            withContext(ioDispatcher) { file.delete() }
            files.download(track.url, file) { _, _ -> }
            track.takeIf { withContext(ioDispatcher) { file.length() > 0 } }
        } catch (exception: IOException) {
            Log.w(LOG_TAG, "Subtitles not saved: ${track.languageTag}", exception)
            withContext(ioDispatcher) { file.delete() }
            null
        }
    }

    private fun Exception.toDownloadError(folder: File): DownloadError =
        when (this) {
            is UnsupportedVideoException -> {
                DownloadError.UNSUPPORTED
            }

            is ExtractionException.Network -> {
                DownloadError.NETWORK
            }

            is ExtractionException.BlockedByYouTube -> {
                DownloadError.BLOCKED
            }

            is StorageFullException -> {
                DownloadError.STORAGE
            }

            is HttpStatusException -> {
                if (code == HTTP_TOO_MANY_REQUESTS) DownloadError.BLOCKED else DownloadError.NETWORK
            }

            // Writing to a full disk fails with a plain IOException.
            is IOException -> {
                if (folder.isAlmostFull()) DownloadError.STORAGE else DownloadError.NETWORK
            }

            else -> {
                DownloadError.UNAVAILABLE
            }
        }

    private fun File.isAlmostFull(): Boolean = isDirectory && usableSpace < FREE_BYTES_KEPT

    /** Adds up the progress of the files, and stores it about once a second. */
    private inner class Progress(
        private val videoId: Long,
        private val onProgress: suspend (Long, Long?) -> Unit,
    ) {
        private val sizes = mutableMapOf<String, Long>()
        private val totals = mutableMapOf<String, Long?>()
        private var initialBytes = 0L
        private var storedAt = 0L
        var height: Int? = null

        private val bytes: Long get() = sizes.values.sum()

        /** Whether this attempt downloaded something. */
        val advanced: Boolean get() = bytes > initialBytes

        /** Reads what is already on disk, and checks that the rest fits. */
        suspend fun start(
            folder: File,
            parts: List<Pair<String, String>>,
        ) {
            val free =
                withContext(ioDispatcher) {
                    parts.forEach { (url, name) ->
                        sizes[name] = folder.resolve(name).length()
                        // The length YouTube writes in its stream URLs; else known at the first answer.
                        totals[name] = url.toUri().getQueryParameter("clen")?.toLongOrNull()
                    }
                    folder.usableSpace
                }
            initialBytes = bytes
            val missing = (total() ?: 0) - bytes
            if (missing > free - FREE_BYTES_KEPT) throw StorageFullException()
            store()
        }

        suspend fun update(
            name: String,
            size: Long,
            total: Long?,
        ) {
            sizes[name] = size
            if (total != null) totals[name] = total
            if (clock() - storedAt >= STORE_INTERVAL_MS) store()
        }

        suspend fun store() {
            storedAt = clock()
            if (!repository.setProgress(videoId, bytes, total(), height)) throw DeletedException()
            onProgress(bytes, total())
        }

        /** Null while the size of a file is unknown. */
        private fun total(): Long? = if (totals.values.any { it == null }) null else totals.values.sumOf { it ?: 0 }
    }

    private class Streams(
        val video: String,
        val audio: String?,
        val height: Int?,
    )

    private class UnsupportedVideoException : Exception("Live, or no stream to download")

    private class StorageFullException : IOException("Not enough free space")

    /** The user deleted the download while it was running. */
    private class DeletedException : Exception()

    private companion object {
        const val LOG_TAG = "SimplePipe"
        const val KEY_SUFFIX = ".key"
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val STORE_INTERVAL_MS = 1_000L

        /** A device with a full disk misbehaves: leave it some room. */
        const val FREE_BYTES_KEPT = 100L * 1024 * 1024
        val RETRY_DELAYS_MS = listOf(2_000L, 10_000L, 30_000L)
    }
}
