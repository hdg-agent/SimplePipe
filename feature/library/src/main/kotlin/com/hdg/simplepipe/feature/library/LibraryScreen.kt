package com.hdg.simplepipe.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.model.BookmarkedPlaylist
import com.hdg.simplepipe.core.data.model.LocalPlaylist
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.core.ui.PlaylistCard
import com.hdg.simplepipe.core.ui.formatFileSize
import org.koin.compose.viewmodel.koinViewModel
import com.hdg.simplepipe.core.ui.R as UiR

/** The Library tab: history, downloads, local playlists and playlists saved from YouTube. */
@Composable
fun LibraryScreen(
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLocalPlaylist: (Long) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryContent(
        state = state,
        onOpenHistory = onOpenHistory,
        onOpenDownloads = onOpenDownloads,
        onOpenLocalPlaylist = onOpenLocalPlaylist,
        onOpenPlaylist = onOpenPlaylist,
        onCreate = viewModel::create,
        onRename = viewModel::rename,
        onDelete = viewModel::delete,
        onRemoveBookmark = viewModel::removeBookmark,
        modifier = modifier,
    )
}

@Composable
internal fun LibraryContent(
    state: LibraryUiState,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLocalPlaylist: (Long) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onRemoveBookmark: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "history") {
            ListItem(
                modifier = Modifier.clickable(onClick = onOpenHistory),
                leadingContent = { Icon(painterResource(UiR.drawable.ic_history), contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.library_history)) },
            )
        }
        item(key = "downloads") {
            ListItem(
                modifier = Modifier.clickable(onClick = onOpenDownloads),
                leadingContent = { Icon(painterResource(UiR.drawable.ic_download), contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.library_downloads)) },
                supportingContent =
                    if (state.downloadedBytes > 0) {
                        { Text(formatFileSize(state.downloadedBytes)) }
                    } else {
                        null
                    },
            )
            HorizontalDivider()
        }
        item(key = "playlists-header") {
            SectionHeader(stringResource(R.string.library_playlists)) {
                TextButton(onClick = { creating = true }) { Text(stringResource(R.string.library_new_playlist)) }
            }
        }
        if (!state.isLoading && state.playlists.isEmpty()) {
            item(key = "playlists-empty") { Hint(stringResource(R.string.library_no_playlists)) }
        }
        items(state.playlists, key = { "local:${it.id}" }) { playlist ->
            LocalPlaylistRow(
                playlist,
                onClick = { onOpenLocalPlaylist(playlist.id) },
                onRename = onRename,
                onDelete = onDelete,
            )
        }
        item(key = "bookmarks-header") { SectionHeader(stringResource(R.string.library_saved_playlists)) }
        if (!state.isLoading && state.bookmarks.isEmpty()) {
            item(key = "bookmarks-empty") { Hint(stringResource(R.string.library_no_saved_playlists)) }
        }
        items(state.bookmarks, key = { "bookmark:${it.id}" }) { bookmark ->
            BookmarkRow(
                bookmark,
                onClick = { onOpenPlaylist(bookmark.url) },
                onRemove = { onRemoveBookmark(bookmark.id) },
            )
        }
    }
    if (creating) {
        NameDialog(
            title = stringResource(R.string.library_new_playlist),
            confirmLabel = stringResource(R.string.library_create),
            onConfirm = onCreate,
            onDismiss = { creating = false },
        )
    }
}

@Composable
private fun LocalPlaylistRow(
    playlist: LocalPlaylist,
    onClick: () -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    PlaylistCard(
        name = playlist.name,
        thumbnailUrl = playlist.thumbnailUrl,
        uploaderName = null,
        videoCount = playlist.videoCount.toLong(),
        onClick = onClick,
        trailing = {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(painterResource(UiR.drawable.ic_more_vert), stringResource(UiR.string.ui_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_rename)) },
                        onClick = {
                            menu = false
                            renaming = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_delete)) },
                        onClick = {
                            menu = false
                            deleting = true
                        },
                    )
                }
            }
        },
    )
    if (renaming) {
        NameDialog(
            title = stringResource(R.string.library_rename),
            confirmLabel = stringResource(R.string.library_rename),
            initialName = playlist.name,
            onConfirm = { onRename(playlist.id, it) },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = stringResource(R.string.library_delete_title, playlist.name),
            text = stringResource(R.string.library_delete_text),
            confirmLabel = stringResource(R.string.library_delete),
            onConfirm = { onDelete(playlist.id) },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun BookmarkRow(
    bookmark: BookmarkedPlaylist,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    PlaylistCard(
        name = bookmark.name ?: bookmark.url,
        thumbnailUrl = bookmark.thumbnailUrl,
        uploaderName = bookmark.uploaderName,
        videoCount = bookmark.videoCount,
        onClick = onClick,
        trailing = {
            IconButton(onClick = onRemove) {
                Icon(painterResource(R.drawable.ic_bookmark_remove), stringResource(R.string.library_remove_saved))
            }
        },
    )
}

@Composable
private fun SectionHeader(
    title: String,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Preview(showBackground = true)
@Composable
private fun LibraryContentPreview() {
    SimplePipeTheme(dynamicColor = false) {
        LibraryContent(
            state =
                LibraryUiState(
                    playlists = listOf(LocalPlaylist(1, "Watch later", 12, null)),
                    bookmarks =
                        listOf(
                            BookmarkedPlaylist(
                                1,
                                "https://www.youtube.com/playlist?list=PL1",
                                "Lectures",
                                null,
                                "Uni",
                                40,
                            ),
                        ),
                    isLoading = false,
                ),
            onOpenHistory = {},
            onOpenDownloads = {},
            onOpenLocalPlaylist = {},
            onOpenPlaylist = {},
            onCreate = {},
            onRename = { _, _ -> },
            onDelete = {},
            onRemoveBookmark = {},
        )
    }
}
