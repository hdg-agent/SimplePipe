package com.hdg.simplepipe.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.model.Download
import com.hdg.simplepipe.core.data.model.DownloadError
import com.hdg.simplepipe.core.data.model.DownloadState
import com.hdg.simplepipe.core.data.toVideoItem
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.MessageBlock
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.formatFileSize
import com.hdg.simplepipe.core.ui.toCardData
import org.koin.compose.viewmodel.koinViewModel
import com.hdg.simplepipe.core.ui.R as UiR

/** The videos saved on the device: their size, their progress, and a button to delete each. */
@Composable
fun DownloadsScreen(
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = koinViewModel(),
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    downloads?.let {
        DownloadsContent(
            downloads = it,
            onRetry = viewModel::retry,
            onDelete = viewModel::delete,
            modifier = modifier,
        )
    }
}

@Composable
internal fun DownloadsContent(
    downloads: List<Download>,
    onRetry: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (downloads.isEmpty()) {
        MessageBlock(stringResource(R.string.library_downloads_empty), modifier)
        return
    }
    val playback = LocalVideoPlayback.current
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "header") {
            val count = pluralStringResource(UiR.plurals.ui_videos, downloads.size, downloads.size.toString())
            Text(
                text = count + " · " + formatFileSize(downloads.sumOf { it.downloadedBytes }),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        items(downloads, key = { it.video.videoId }) { download ->
            DownloadRow(
                download = download,
                onPlay = { playback.play(listOf(download.video.toVideoItem()), 0) },
                onRetry = { onRetry(download.video.videoId) },
                onDelete = { onDelete(download.video.videoId) },
            )
        }
    }
}

@Composable
private fun DownloadRow(
    download: Download,
    onPlay: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    var deleting by rememberSaveable { mutableStateOf(false) }
    Column {
        VideoCard(
            video = download.video.toCardData(),
            onClick = onPlay,
            trailing = {
                IconButton(onClick = { deleting = true }) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.library_delete_download))
                }
            },
        )
        DownloadStatus(download, onRetry)
    }
    if (deleting) {
        ConfirmDialog(
            title = stringResource(R.string.library_delete_download),
            text =
                stringResource(
                    R.string.library_delete_download_text,
                    download.video.title,
                    formatFileSize(download.downloadedBytes),
                ),
            confirmLabel = stringResource(R.string.library_delete),
            onConfirm = onDelete,
            onDismiss = { deleting = false },
        )
    }
}

/** Under the video: its quality and size once downloaded, else the progress or the failure. */
@Composable
private fun DownloadStatus(
    download: Download,
    onRetry: () -> Unit,
) {
    val isFailed = download.state == DownloadState.FAILED
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = statusText(download),
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (isFailed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = Modifier.weight(1f),
            )
            if (isFailed) TextButton(onClick = onRetry) { Text(stringResource(UiR.string.ui_retry)) }
        }
        if (download.state == DownloadState.DOWNLOADING) {
            val total = download.totalBytes
            val bar = Modifier.fillMaxWidth().padding(top = 4.dp, end = 12.dp)
            if (total != null && total > 0) {
                LinearProgressIndicator(progress = { download.downloadedBytes.toFloat() / total }, modifier = bar)
            } else {
                LinearProgressIndicator(bar)
            }
        }
    }
}

@Composable
private fun statusText(download: Download): String {
    val size = formatFileSize(download.downloadedBytes)
    val quality = download.height?.takeIf { it > 0 }?.let { stringResource(R.string.library_download_quality, it) }
    return when (download.state) {
        DownloadState.QUEUED -> {
            stringResource(R.string.library_download_queued)
        }

        DownloadState.DOWNLOADING -> {
            val progress =
                download.totalBytes?.let {
                    stringResource(R.string.library_download_progress, size, formatFileSize(it))
                } ?: size
            listOfNotNull(quality, progress).joinToString(" · ")
        }

        DownloadState.COMPLETED -> {
            listOfNotNull(quality, size).joinToString(" · ")
        }

        DownloadState.FAILED -> {
            stringResource(download.error.message())
        }
    }
}

private fun DownloadError?.message(): Int =
    when (this) {
        DownloadError.NETWORK -> R.string.library_download_error_network
        DownloadError.BLOCKED -> UiR.string.ui_error_blocked
        DownloadError.STORAGE -> R.string.library_download_error_storage
        DownloadError.UNSUPPORTED -> R.string.library_download_error_unsupported
        DownloadError.UNAVAILABLE, null -> R.string.library_download_error_unavailable
    }
