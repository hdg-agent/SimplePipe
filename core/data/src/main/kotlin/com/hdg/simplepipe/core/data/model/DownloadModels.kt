package com.hdg.simplepipe.core.data.model

import com.hdg.simplepipe.core.extractor.model.SubtitleTrack
import java.io.File

/** Where a video's download stands. */
enum class DownloadState {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

/** Why a download failed, as far as the user can act on it. */
enum class DownloadError {
    /** The connection was lost, or YouTube kept refusing the files. */
    NETWORK,

    /** YouTube limits requests (HTTP 429) or asks for a captcha. */
    BLOCKED,

    /** The video cannot be read: private, deleted, age-restricted, or not understood. */
    UNAVAILABLE,

    /** The device has no room left. */
    STORAGE,

    /** Live streams, and videos YouTube only serves as a playlist of segments. */
    UNSUPPORTED,
}

/** An entry of the downloads screen. */
data class Download(
    val video: VideoEntry,
    val state: DownloadState,
    /** Space used on the device. */
    val downloadedBytes: Long,
    /** Size once downloaded, or null until it is known. */
    val totalBytes: Long?,
    /** Quality ("720p"), or null until it is known. */
    val height: Int?,
    /** Set when [state] is [DownloadState.FAILED]. */
    val error: DownloadError?,
)

/** A video whose files are to be downloaded into [folder]. */
data class PendingDownload(
    val videoId: Long,
    val url: String,
    val title: String,
    val folder: File,
)

/** The files of a downloaded video. YouTube serves audio and video apart, except for old videos. */
data class DownloadedMedia(
    val video: File,
    val audio: File?,
    /** The saved subtitles; [SubtitleTrack.url] is a `file:` URL. */
    val subtitles: SubtitleTrack?,
)
