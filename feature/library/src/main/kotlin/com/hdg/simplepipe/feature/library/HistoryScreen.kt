package com.hdg.simplepipe.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.toVideoItem
import com.hdg.simplepipe.core.ui.LoadMoreEffect
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.MessageBlock
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.VideoMenuButton
import com.hdg.simplepipe.core.ui.WatchedToggle
import com.hdg.simplepipe.core.ui.toCardData
import org.koin.compose.viewmodel.koinViewModel

/** Watched videos, most recent first. */
@Composable
fun HistoryScreen(
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryContent(
        state = state,
        onLoadMore = viewModel::loadMore,
        onRemove = viewModel::remove,
        onClear = viewModel::clear,
        onWatchedChange = viewModel::setWatched,
        onOpenChannel = onOpenChannel,
        modifier = modifier,
    )
}

@Composable
internal fun HistoryContent(
    state: HistoryUiState,
    onLoadMore: () -> Unit,
    onRemove: (Long) -> Unit,
    onClear: () -> Unit,
    onWatchedChange: (Long, Boolean) -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var clearing by rememberSaveable { mutableStateOf(false) }
    if (state.isLoading) return
    if (state.entries.isEmpty()) {
        MessageBlock(stringResource(R.string.library_history_empty), modifier)
        return
    }
    val listState = rememberLazyListState()
    LoadMoreEffect(listState = listState, canLoadMore = state.canLoadMore, onLoadMore = onLoadMore)
    val playback = LocalVideoPlayback.current
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        item(key = "header") {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { clearing = true }) { Text(stringResource(R.string.library_clear_history)) }
            }
        }
        items(state.entries, key = { it.video.videoId }) { entry ->
            val video = entry.video
            VideoCard(
                video = video.toCardData(),
                onClick = { playback.play(listOf(video.toVideoItem()), 0) },
                trailing = {
                    Column {
                        WatchedToggle(watched = video.watched, onWatchedChange = { onWatchedChange(video.videoId, it) })
                        VideoMenuButton(video = video.toVideoItem(), onOpenChannel = onOpenChannel) { close ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.library_remove_from_history)) },
                                onClick = {
                                    close()
                                    onRemove(video.videoId)
                                },
                            )
                        }
                    }
                },
            )
        }
    }
    if (clearing) {
        ConfirmDialog(
            title = stringResource(R.string.library_clear_history),
            text = stringResource(R.string.library_clear_history_text),
            confirmLabel = stringResource(R.string.library_clear),
            onConfirm = onClear,
            onDismiss = { clearing = false },
        )
    }
}
