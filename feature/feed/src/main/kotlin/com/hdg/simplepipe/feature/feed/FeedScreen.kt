package com.hdg.simplepipe.feature.feed

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.model.RefreshProgress
import com.hdg.simplepipe.core.data.model.SubscriptionGroup
import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.data.model.WatchedFilter
import com.hdg.simplepipe.core.data.toVideoItem
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.core.ui.LoadMoreEffect
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.SwipeToDownload
import com.hdg.simplepipe.core.ui.TopBarActions
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.VideoMenuButton
import com.hdg.simplepipe.core.ui.WatchedToggle
import com.hdg.simplepipe.core.ui.toCardData
import org.koin.compose.viewmodel.koinViewModel

/** The subscription feed. [onOpenSubscriptions] leads to importing subscriptions when there are none. */
@Composable
fun FeedScreen(
    onOpenSubscriptions: () -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                is FeedMessage.Refreshed -> {
                    val text =
                        if (message.rateLimited) {
                            resources.getString(R.string.feed_refresh_rate_limited)
                        } else if (message.offline) {
                            resources.getString(R.string.feed_refresh_offline)
                        } else if (message.failures > 0) {
                            resources.getQuantityString(
                                R.plurals.feed_refresh_failures,
                                message.failures,
                                message.failures,
                            )
                        } else {
                            resources.getQuantityString(
                                R.plurals.feed_refresh_new_videos,
                                message.newVideos,
                                message.newVideos,
                            )
                        }
                    snackbarHostState.showSnackbar(text)
                }
            }
        }
    }
    TopBarActions {
        WatchedFilterButton(selected = state.filter.watched, onSelect = viewModel::setWatchedFilter)
    }
    Box(modifier = modifier.fillMaxSize()) {
        FeedContent(
            state = state,
            onRefresh = viewModel::refresh,
            onGroupChange = viewModel::setGroup,
            onWatchedChange = viewModel::setWatched,
            onLoadMore = viewModel::loadMore,
            onOpenSubscriptions = onOpenSubscriptions,
            onOpenChannel = onOpenChannel,
        )
        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedContent(
    state: FeedUiState,
    onRefresh: () -> Unit,
    onGroupChange: (Long?) -> Unit,
    onWatchedChange: (Long, Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        GroupFilters(
            selectedGroupId = state.filter.groupId,
            groups = state.groups,
            onGroupChange = onGroupChange,
        )
        RefreshIndicator(state.refresh)
        PullToRefreshBox(
            isRefreshing = state.refresh != null,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoading -> Unit
                !state.hasSubscriptions -> NoSubscriptions(onOpenSubscriptions)
                state.entries.isEmpty() -> EmptyFeed(state.filter.watched)
                else -> VideoList(state, onWatchedChange, onLoadMore, onOpenChannel)
            }
        }
    }
}

@Composable
private fun GroupFilters(
    selectedGroupId: Long?,
    groups: List<SubscriptionGroup>,
    onGroupChange: (Long?) -> Unit,
) {
    if (groups.isEmpty()) return
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selectedGroupId == null,
            onClick = { onGroupChange(null) },
            label = { Text(stringResource(R.string.feed_filter_all_groups)) },
        )
        groups.forEach { group ->
            FilterChip(
                selected = selectedGroupId == group.id,
                onClick = { onGroupChange(group.id) },
                label = { Text(group.name) },
            )
        }
    }
}

/**
 * An eye that opens the choice between unwatched, all and watched videos.
 * It is crossed out while only unwatched videos are shown, the default.
 */
@Composable
internal fun WatchedFilterButton(
    selected: WatchedFilter,
    onSelect: (WatchedFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter =
                    painterResource(
                        if (selected ==
                            WatchedFilter.UNWATCHED
                        ) {
                            R.drawable.ic_visibility_off
                        } else {
                            R.drawable.ic_visibility
                        },
                    ),
                contentDescription = stringResource(R.string.feed_filter_menu, stringResource(selected.label)),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(WatchedFilter.UNWATCHED, WatchedFilter.ALL, WatchedFilter.WATCHED).forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    leadingIcon = { RadioButton(selected = option == selected, onClick = null) },
                )
            }
        }
    }
}

@Composable
private fun RefreshIndicator(progress: RefreshProgress?) {
    if (progress == null || progress.total == 0) {
        Spacer(Modifier.height(4.dp))
    } else {
        LinearProgressIndicator(
            progress = { progress.done.toFloat() / progress.total },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(4.dp),
        )
    }
}

@Composable
private fun VideoList(
    state: FeedUiState,
    onWatchedChange: (Long, Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onOpenChannel: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    LoadMoreEffect(listState = listState, canLoadMore = state.canLoadMore, onLoadMore = onLoadMore)
    val playback = LocalVideoPlayback.current
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(state.entries, key = { it.videoId }) { entry ->
            val video = entry.toVideoItem()
            SwipeToDownload(video = video, modifier = Modifier.animateItem()) {
                VideoCard(
                    video = entry.toCardData(),
                    onClick = { playback.play(state.entries.map { it.toVideoItem() }, state.entries.indexOf(entry)) },
                    trailing = {
                        Column {
                            WatchedToggle(
                                watched = entry.watched,
                                onWatchedChange = { watched -> onWatchedChange(entry.videoId, watched) },
                            )
                            VideoMenuButton(video = video, onOpenChannel = onOpenChannel)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun NoSubscriptions(onOpenSubscriptions: () -> Unit) {
    CenteredMessage(stringResource(R.string.feed_no_subscriptions)) {
        Button(onClick = onOpenSubscriptions) { Text(stringResource(R.string.feed_open_subscriptions)) }
    }
}

@Composable
private fun EmptyFeed(watched: WatchedFilter) {
    val message =
        when (watched) {
            WatchedFilter.UNWATCHED -> R.string.feed_empty_unwatched
            else -> R.string.feed_empty
        }
    CenteredMessage(stringResource(message))
}

@Composable
private fun CenteredMessage(
    text: String,
    action: @Composable () -> Unit = {},
) {
    // Scrollable so that pull-to-refresh also works on an empty feed.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(24.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                action()
            }
        }
    }
}

private val WatchedFilter.label: Int
    get() =
        when (this) {
            WatchedFilter.UNWATCHED -> R.string.feed_filter_unwatched
            WatchedFilter.ALL -> R.string.feed_filter_all
            WatchedFilter.WATCHED -> R.string.feed_filter_watched
        }

@Preview(showBackground = true)
@Composable
private fun FeedContentPreview() {
    SimplePipeTheme(dynamicColor = false) {
        FeedContent(
            state =
                FeedUiState(
                    entries = listOf(previewEntry(1), previewEntry(2, watched = true)),
                    groups = listOf(SubscriptionGroup(1, "Music", 0, emptySet())),
                    refresh = RefreshProgress(3, 10),
                    isLoading = false,
                ),
            onRefresh = {},
            onGroupChange = {},
            onWatchedChange = { _, _ -> },
            onLoadMore = {},
            onOpenSubscriptions = {},
            onOpenChannel = {},
        )
    }
}

private fun previewEntry(
    id: Long,
    watched: Boolean = false,
) = VideoEntry(
    videoId = id,
    url = "https://www.youtube.com/watch?v=preview$id",
    title = "A video title that is long enough to wrap on two lines in the feed",
    durationSeconds = 754,
    uploaderName = "Channel name",
    uploaderUrl = null,
    thumbnailUrl = null,
    viewCount = 123_456,
    uploadDate = System.currentTimeMillis() - 3 * 60 * 60 * 1000,
    isUploadDateApproximation = false,
    isShort = false,
    isLive = false,
    isMembersOnly = false,
    watched = watched,
    positionMs = 300_000,
)
