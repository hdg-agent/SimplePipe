package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.hdg.simplepipe.core.extractor.model.VideoItem

/**
 * The "more" button of a video row: play next, add to the queue, add to a playlist, download,
 * open the channel when [onOpenChannel] is given, share, open in the browser, and the screen's
 * own [extraItems], which receive a callback that closes the menu.
 */
@Composable
fun VideoMenuButton(
    video: VideoItem,
    modifier: Modifier = Modifier,
    onOpenChannel: ((String) -> Unit)? = null,
    extraItems: @Composable ColumnScope.(close: () -> Unit) -> Unit = {},
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var addingToPlaylist by rememberSaveable { mutableStateOf(false) }
    val playback = LocalVideoPlayback.current
    val context = LocalContext.current
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.ui_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ui_play_next)) },
                onClick = {
                    expanded = false
                    playback.playNext(video)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ui_add_to_queue)) },
                onClick = {
                    expanded = false
                    playback.enqueue(video)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ui_add_to_playlist)) },
                onClick = {
                    expanded = false
                    addingToPlaylist = true
                },
            )
            rememberDownloadAction(video)?.let { action ->
                DropdownMenuItem(
                    text = { Text(stringResource(action.label)) },
                    enabled = action.onClick != null,
                    onClick = {
                        expanded = false
                        action.onClick?.invoke()
                    },
                )
            }
            val channelUrl = video.uploaderUrl
            if (onOpenChannel != null && channelUrl != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.ui_open_channel)) },
                    onClick = {
                        expanded = false
                        onOpenChannel(channelUrl)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ui_share)) },
                onClick = {
                    expanded = false
                    ExternalLinks.share(context, video.url, video.title)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ui_open_in_browser)) },
                onClick = {
                    expanded = false
                    ExternalLinks.openInBrowser(context, video.url)
                },
            )
            extraItems { expanded = false }
        }
    }
    if (addingToPlaylist) {
        AddToPlaylistDialog(video = video, onDismiss = { addingToPlaylist = false })
    }
}
