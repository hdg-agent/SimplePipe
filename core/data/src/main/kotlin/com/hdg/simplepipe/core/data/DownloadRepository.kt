package com.hdg.simplepipe.core.data

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.data.model.Download
import com.hdg.simplepipe.core.data.model.DownloadError
import com.hdg.simplepipe.core.data.model.DownloadState
import com.hdg.simplepipe.core.data.model.DownloadedMedia
import com.hdg.simplepipe.core.data.model.PendingDownload
import com.hdg.simplepipe.core.data.settings.subtitleLanguageLabel
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.DownloadEntity
import com.hdg.simplepipe.core.extractor.model.SubtitleTrack
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

/** Starts the work that downloads the queued videos; `core:player` provides it. */
fun interface DownloadScheduler {
    fun schedule()
}

/**
 * Videos saved for offline playback: the list and its states are in the database, the files in
 * one folder per video under [directory] (ADR 0019).
 */
class DownloadRepository(
    private val database: SimplePipeDatabase,
    private val directory: File,
    private val scheduler: DownloadScheduler,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao = database.downloadDao()

    /** Every download, most recently asked for first. */
    fun observeDownloads(): Flow<List<Download>> =
        dao.observeVideos().map { rows ->
            rows.map { row ->
                Download(
                    video = row.video.toEntry(row.watched, row.positionMs),
                    state = stateOf(row.status),
                    downloadedBytes = row.downloadedBytes,
                    totalBytes = row.totalBytes,
                    height = row.height,
                    error = row.error?.let { name -> DownloadError.entries.firstOrNull { it.name == name } },
                )
            }
        }

    /** The state of the video at [url], or null when it is not downloaded. */
    fun observeState(url: String): Flow<DownloadState?> =
        dao.observeStatus(url).map { status -> status?.let(::stateOf) }.distinctUntilChanged()

    /** Space the downloads use, in bytes. */
    fun observeTotalBytes(): Flow<Long> = dao.observeTotalBytes().distinctUntilChanged()

    /** Queues [video]; one already queued or downloaded is left as is, a failed one is tried again. */
    suspend fun download(video: VideoItem) {
        database.withWriteTransaction {
            val videoId = database.storeVideo(video)
            dao.insert(DownloadEntity(videoId = videoId, createdAt = now()))
            dao.requeueFailed(videoId)
        }
        scheduler.schedule()
    }

    /** Tries a failed download again; it goes on from the bytes already on disk. */
    suspend fun retry(videoId: Long) {
        dao.requeueFailed(videoId)
        scheduler.schedule()
    }

    /** Deletes the files of the video, and stops its download if it is running. */
    suspend fun delete(videoId: Long) {
        // The row goes first: the running download notices, and nothing plays half-deleted files.
        dao.delete(videoId)
        deleteFiles(videoId)
    }

    /** The files of the video at [url], or null when it must be streamed. */
    suspend fun media(url: String): DownloadedMedia? {
        val download = dao.getByUrl(url)?.takeIf { it.status == DownloadEntity.STATUS_COMPLETED } ?: return null
        return withContext(ioDispatcher) {
            val folder = folder(download.videoId)
            val video = folder.resolve(VIDEO_FILE)
            if (!video.isFile) return@withContext null
            DownloadedMedia(
                video = video,
                audio = folder.resolve(AUDIO_FILE).takeIf(File::isFile),
                subtitles = download.subtitles(folder.resolve(SUBTITLES_FILE)),
            )
        }
    }

    /** The next video to download, or null when the queue is empty. */
    suspend fun next(): PendingDownload? =
        dao.getNext()?.let { PendingDownload(it.id, it.url, it.title, folder(it.id)) }

    /** Stores the progress. Returns false once the user deleted the download: it must stop. */
    suspend fun setProgress(
        videoId: Long,
        downloadedBytes: Long,
        totalBytes: Long?,
        height: Int?,
    ): Boolean = dao.setProgress(videoId, downloadedBytes, totalBytes, height) > 0

    /**
     * Makes the video playable offline. [subtitles] describes the saved subtitle file, if any.
     * Returns false if the user deleted the download meanwhile.
     */
    suspend fun complete(
        videoId: Long,
        subtitles: SubtitleTrack?,
    ): Boolean {
        val bytes = withContext(ioDispatcher) { folder(videoId).listFiles().orEmpty().sumOf(File::length) }
        return dao.complete(videoId, bytes, subtitles?.languageTag, subtitles?.mimeType) > 0
    }

    suspend fun fail(
        videoId: Long,
        error: DownloadError,
    ) {
        dao.fail(videoId, error.name)
    }

    suspend fun deleteFiles(videoId: Long) {
        withContext(ioDispatcher) { folder(videoId).deleteRecursively() }
    }

    /** Deletes the files no download refers to, left by a deletion that was interrupted. */
    suspend fun deleteOrphanFiles() {
        withContext(ioDispatcher) {
            // Folders are listed before the rows: a download that starts now has its row already.
            val folders = directory.listFiles().orEmpty()
            if (folders.isEmpty()) return@withContext
            val known = dao.getVideoIds().map(Long::toString).toSet()
            folders.filterNot { it.name in known }.forEach(File::deleteRecursively)
        }
    }

    private fun folder(videoId: Long): File = directory.resolve(videoId.toString())

    private fun stateOf(status: String): DownloadState =
        DownloadState.entries.firstOrNull { it.name == status } ?: DownloadState.FAILED

    private fun DownloadEntity.subtitles(file: File): SubtitleTrack? {
        val language = subtitleLanguage ?: return null
        val mimeType = subtitleMimeType ?: return null
        if (!file.isFile) return null
        return SubtitleTrack(
            url = file.toURI().toString(),
            mimeType = mimeType,
            languageTag = language,
            label = subtitleLanguageLabel(language),
            isAutoGenerated = false,
        )
    }

    companion object {
        const val VIDEO_FILE = "video"
        const val AUDIO_FILE = "audio"
        const val SUBTITLES_FILE = "subtitles"
    }
}
