package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.data.PlaylistRepository
import com.hdg.simplepipe.core.data.model.LocalPlaylist
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

data class AddToPlaylistState(
    val playlists: List<LocalPlaylist> = emptyList(),
    /** Playlists that already hold the video. */
    val containing: Set<Long> = emptySet(),
)

class AddToPlaylistViewModel(
    private val video: VideoItem,
    private val repository: PlaylistRepository,
) : ViewModel() {
    val state: StateFlow<AddToPlaylistState> =
        combine(repository.observePlaylists(), repository.observePlaylistsContaining(video.url), ::AddToPlaylistState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AddToPlaylistState())

    fun addTo(playlistId: Long) {
        viewModelScope.launch { repository.add(playlistId, video) }
    }

    fun createWithVideo(name: String) {
        viewModelScope.launch { repository.create(name, firstVideo = video) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/** Lets the user add [video] to a local playlist, or to a new one. */
@Composable
fun AddToPlaylistDialog(
    video: VideoItem,
    onDismiss: () -> Unit,
    viewModel: AddToPlaylistViewModel = koinViewModel(key = "add-to-playlist:${video.url}") { parametersOf(video) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var newName by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_add_to_playlist)) },
        text = {
            Column {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(state.playlists, key = { it.id }) { playlist ->
                        val alreadyIn = playlist.id in state.containing
                        ListItem(
                            modifier =
                                Modifier.clickable(enabled = !alreadyIn) {
                                    viewModel.addTo(playlist.id)
                                    onDismiss()
                                },
                            headlineContent = { Text(playlist.name) },
                            supportingContent = {
                                Text(
                                    pluralStringResource(
                                        R.plurals.ui_videos,
                                        playlist.videoCount,
                                        playlist.videoCount.toString(),
                                    ),
                                )
                            },
                            trailingContent =
                                if (alreadyIn) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check_circle),
                                            contentDescription = stringResource(R.string.ui_already_in_playlist),
                                        )
                                    }
                                } else {
                                    null
                                },
                        )
                    }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.ui_new_playlist)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions =
                        KeyboardActions(onDone = {
                            if (newName.isNotBlank()) {
                                viewModel.createWithVideo(newName)
                                onDismiss()
                            }
                        }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = newName.isNotBlank(),
                onClick = {
                    viewModel.createWithVideo(newName)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.ui_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
