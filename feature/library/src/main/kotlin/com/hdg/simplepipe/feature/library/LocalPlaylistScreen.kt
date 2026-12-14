package com.hdg.simplepipe.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.hdg.simplepipe.core.data.toVideoItem
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.MessageBlock
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.VideoMenuButton
import com.hdg.simplepipe.core.ui.WatchedToggle
import com.hdg.simplepipe.core.ui.toCardData
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import com.hdg.simplepipe.core.ui.R as UiR

/** A local playlist: its videos, in order, with reordering and removal from each video's menu. */
@Composable
fun LocalPlaylistScreen(
    id: Long,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LocalPlaylistViewModel = koinViewModel(key = "local-playlist:$id") { parametersOf(id) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LocalPlaylistContent(
        state = state,
        onRename = viewModel::rename,
        onRemove = viewModel::remove,
        onMove = viewModel::move,
        onWatchedChange = viewModel::setWatched,
        onOpenChannel = onOpenChannel,
        modifier = modifier,
    )
}

@Composable
internal fun LocalPlaylistContent(
    state: LocalPlaylistUiState,
    onRename: (String) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onWatchedChange: (Long, Boolean) -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    val name = state.name
    if (state.isLoading) return
    if (name == null) {
        MessageBlock(stringResource(R.string.library_playlist_deleted), modifier)
        return
    }
    val playback = LocalVideoPlayback.current
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "header") {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text =
                            pluralStringResource(
                                UiR.plurals.ui_videos,
                                state.entries.size,
                                state.entries.size.toString(),
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { renaming = true }) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.library_rename))
                }
            }
        }
        if (state.entries.isEmpty()) {
            item(key = "empty") { MessageBlock(stringResource(R.string.library_playlist_empty)) }
        }
        // A video may appear twice, so rows are keyed by position.
        items(state.entries, key = { it.position }) { entry ->
            val video = entry.video
            VideoCard(
                video = video.toCardData(),
                onClick = { playback.play(state.entries.map { it.video.toVideoItem() }, entry.position) },
                trailing = {
                    Column {
                        WatchedToggle(watched = video.watched, onWatchedChange = { onWatchedChange(video.videoId, it) })
                        VideoMenuButton(video = video.toVideoItem(), onOpenChannel = onOpenChannel) { close ->
                            if (entry.position > 0) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.library_move_up)) },
                                    onClick = {
                                        close()
                                        onMove(entry.position, entry.position - 1)
                                    },
                                )
                            }
                            if (entry.position < state.entries.lastIndex) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.library_move_down)) },
                                    onClick = {
                                        close()
                                        onMove(entry.position, entry.position + 1)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.library_remove_from_playlist)) },
                                onClick = {
                                    close()
                                    onRemove(entry.position)
                                },
                            )
                        }
                    }
                },
            )
        }
    }
    if (renaming) {
        NameDialog(
            title = stringResource(R.string.library_rename),
            confirmLabel = stringResource(R.string.library_rename),
            initialName = name,
            onConfirm = onRename,
            onDismiss = { renaming = false },
        )
    }
}
