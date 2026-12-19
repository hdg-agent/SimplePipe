package com.hdg.simplepipe.feature.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.ui.LinkActions
import com.hdg.simplepipe.core.ui.LoadMoreEffect
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.MessageBlock
import com.hdg.simplepipe.core.ui.TopBarActions
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.VideoMenuButton
import com.hdg.simplepipe.core.ui.formatCount
import com.hdg.simplepipe.core.ui.loadMoreFooter
import com.hdg.simplepipe.core.ui.messageRes
import com.hdg.simplepipe.core.ui.toCardData
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import com.hdg.simplepipe.core.ui.R as UiR

/** A YouTube playlist: header, bookmark and its videos. */
@Composable
fun PlaylistScreen(
    url: String,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaylistViewModel = koinViewModel(key = "playlist:$url") { parametersOf(url) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Also while loading or after a failure: the browser is a way out when SimplePipe cannot read it.
    TopBarActions { LinkActions(url = url, title = (state.playlist as? Loadable.Loaded)?.value?.name) }
    PlaylistContent(
        state = state,
        onRetry = viewModel::load,
        onLoadMore = viewModel::loadMore,
        onToggleBookmark = viewModel::toggleBookmark,
        onOpenChannel = onOpenChannel,
        modifier = modifier,
    )
}

@Composable
internal fun PlaylistContent(
    state: PlaylistUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val playlist = state.playlist) {
        Loadable.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }

        is Loadable.Failed -> {
            MessageBlock(stringResource(playlist.error.messageRes()), modifier, onRetry = onRetry)
        }

        is Loadable.Loaded -> {
            val playback = LocalVideoPlayback.current
            val listState = rememberLazyListState()
            LoadMoreEffect(listState = listState, canLoadMore = state.videos.canLoadMore, onLoadMore = onLoadMore)
            LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
                item(key = "header") {
                    Header(
                        playlist = playlist.value,
                        isBookmarked = state.bookmark != null,
                        onToggleBookmark = onToggleBookmark,
                        onOpenChannel = onOpenChannel,
                    )
                }
                items(state.videos.items, key = { it.url }) { video ->
                    VideoCard(
                        video = video.toCardData(),
                        onClick = { playback.play(state.videos.items, state.videos.items.indexOf(video)) },
                        trailing = { VideoMenuButton(video = video, onOpenChannel = onOpenChannel) },
                    )
                }
                loadMoreFooter(state.videos, onLoadMore)
            }
        }
    }
}

@Composable
private fun Header(
    playlist: PlaylistDetails,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpenChannel: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(16.dp)) {
        AsyncImage(
            model = playlist.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Row(modifier = Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(playlist.name, style = MaterialTheme.typography.titleLarge)
                val uploaderUrl = playlist.uploaderUrl
                playlist.uploaderName?.let { uploader ->
                    Text(
                        text = uploader,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier =
                            if (uploaderUrl != null) {
                                Modifier.clickable(
                                    onClickLabel = stringResource(UiR.string.ui_open_channel),
                                    role = Role.Button,
                                ) { onOpenChannel(uploaderUrl) }
                            } else {
                                Modifier
                            },
                    )
                }
                playlist.videoCount?.let { count ->
                    Text(
                        text =
                            pluralStringResource(
                                UiR.plurals.ui_videos,
                                count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                formatCount(count),
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconToggleButton(checked = isBookmarked, onCheckedChange = { onToggleBookmark() }) {
                Icon(
                    painter =
                        painterResource(
                            if (isBookmarked) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border,
                        ),
                    contentDescription =
                        stringResource(
                            if (isBookmarked) R.string.playlist_remove_bookmark else R.string.playlist_bookmark,
                        ),
                )
            }
        }
    }
}
