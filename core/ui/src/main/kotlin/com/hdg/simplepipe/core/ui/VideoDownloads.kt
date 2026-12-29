package com.hdg.simplepipe.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.model.DownloadState
import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Downloads available from any list; the app provides the implementation, as for [VideoPlayback]. */
interface VideoDownloads {
    /** The state of the video at [url], or null when it is not downloaded. */
    fun observeState(url: String): Flow<DownloadState?>

    /** Saves [video] on the device, to watch it later without a connection. */
    fun download(video: VideoItem)
}

/** Does nothing: previews and tests run without storage. */
private object NoVideoDownloads : VideoDownloads {
    override fun observeState(url: String): Flow<DownloadState?> = flowOf(null)

    override fun download(video: VideoItem) = Unit
}

/** The app's [VideoDownloads]. */
val LocalVideoDownloads = staticCompositionLocalOf<VideoDownloads> { NoVideoDownloads }

/** Live and upcoming videos have no file to save yet. */
internal val VideoItem.isDownloadable: Boolean
    get() = type != VideoType.LIVE && availability != Availability.UPCOMING

/** Whether asking for the download does something: it was never asked for, or it failed. */
internal val DownloadState?.canStart: Boolean
    get() = this == null || this == DownloadState.FAILED

/** A "download" button's label, and its action: null while there is nothing to do. */
@Immutable
class DownloadAction(
    @param:StringRes val label: Int,
    val onClick: (() -> Unit)?,
)

/** The download button for [video], or null for videos that cannot be downloaded (live, upcoming). */
@Composable
fun rememberDownloadAction(video: VideoItem): DownloadAction? {
    if (!video.isDownloadable) return null
    val downloads = LocalVideoDownloads.current
    val states = remember(downloads, video.url) { downloads.observeState(video.url) }
    val state by states.collectAsStateWithLifecycle(initialValue = null)
    return remember(downloads, video, state) {
        when (state) {
            null, DownloadState.FAILED -> DownloadAction(R.string.ui_download) { downloads.download(video) }
            DownloadState.QUEUED, DownloadState.DOWNLOADING -> DownloadAction(R.string.ui_downloading, onClick = null)
            DownloadState.COMPLETED -> DownloadAction(R.string.ui_downloaded, onClick = null)
        }
    }
}
