package com.hdg.simplepipe.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DockedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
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
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.core.extractor.YouTubeLinks
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResult
import com.hdg.simplepipe.core.ui.ChannelCard
import com.hdg.simplepipe.core.ui.LoadMoreEffect
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.MessageBlock
import com.hdg.simplepipe.core.ui.PlaylistCard
import com.hdg.simplepipe.core.ui.RemoteList
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.VideoMenuButton
import com.hdg.simplepipe.core.ui.VideoPlayback
import com.hdg.simplepipe.core.ui.loadMoreFooter
import com.hdg.simplepipe.core.ui.messageRes
import com.hdg.simplepipe.core.ui.rememberLinkOpener
import com.hdg.simplepipe.core.ui.toCardData
import org.koin.compose.viewmodel.koinViewModel
import com.hdg.simplepipe.core.ui.R as UiR

/**
 * YouTube search, with suggestions while typing and results by kind. The search field is the
 * screen's top bar: it holds the back button. A YouTube link typed or pasted in it opens the
 * video, channel or playlist directly.
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val linkOpener = rememberLinkOpener()
    SearchContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        // A pasted YouTube link opens what it points to instead of searching for its text.
        onSearch = { query ->
            if (YouTubeLinks.isLinkOnly(query)) linkOpener.open(query.trim()) else viewModel.search(query)
        },
        onForget = viewModel::forget,
        onFilterChange = viewModel::setFilter,
        onLoadMore = viewModel::loadMore,
        onBack = onBack,
        onOpenChannel = onOpenChannel,
        onOpenPlaylist = onOpenPlaylist,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchContent(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onForget: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onLoadMore: () -> Unit,
    onBack: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Suggestions show until a query is submitted, so the screen opens ready to type.
    var expanded by rememberSaveable { mutableStateOf(state.submittedQuery == null) }
    val submit = { text: String ->
        expanded = false
        onSearch(text)
    }
    Column(modifier = modifier.fillMaxSize()) {
        DockedSearchBar(
            inputField = {
                SearchBarDefaults.InputField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    onSearch = submit,
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = {
                        IconButton(onClick = onBack) {
                            Icon(painterResource(UiR.drawable.ic_arrow_back), stringResource(R.string.search_back))
                        }
                    },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(painterResource(UiR.drawable.ic_close), stringResource(R.string.search_clear))
                            }
                        }
                    },
                )
            },
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier =
                Modifier
                    .fillMaxWidth()
                    // The app's Scaffold already pads below the status bar.
                    .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Suggestions(state.suggestions, onPick = submit, onFill = onQueryChange, onForget = onForget)
        }
        Filters(state.filter, onFilterChange)
        Results(state, onSearch, onLoadMore, onOpenChannel, onOpenPlaylist)
    }
}

@Composable
private fun Suggestions(
    suggestions: List<Suggestion>,
    onPick: (String) -> Unit,
    onFill: (String) -> Unit,
    onForget: (String) -> Unit,
) {
    LazyColumn {
        items(suggestions, key = { "${it.isHistory}:${it.text}" }) { suggestion ->
            ListItem(
                modifier = Modifier.clickable { onPick(suggestion.text) },
                leadingContent = {
                    Icon(
                        painterResource(if (suggestion.isHistory) UiR.drawable.ic_history else UiR.drawable.ic_search),
                        contentDescription = null,
                    )
                },
                headlineContent = { Text(suggestion.text) },
                trailingContent = {
                    Row {
                        if (suggestion.isHistory) {
                            IconButton(onClick = { onForget(suggestion.text) }) {
                                Icon(painterResource(UiR.drawable.ic_close), stringResource(R.string.search_forget))
                            }
                        }
                        IconButton(onClick = { onFill(suggestion.text) }) {
                            Icon(painterResource(R.drawable.ic_north_west), stringResource(R.string.search_fill))
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun Filters(
    selected: SearchFilter,
    onFilterChange: (SearchFilter) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onFilterChange(filter) },
                label = { Text(stringResource(filter.label)) },
            )
        }
    }
}

@Composable
private fun Results(
    state: SearchUiState,
    onSearch: (String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    when (val outcome = state.outcome) {
        SearchOutcome.Idle -> {
            Unit
        }

        SearchOutcome.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }

        is SearchOutcome.Failed -> {
            MessageBlock(
                message = stringResource(outcome.error.messageRes()),
                onRetry = { state.submittedQuery?.let(onSearch) },
            )
        }

        is SearchOutcome.Results -> {
            val listState = rememberLazyListState()
            LoadMoreEffect(listState = listState, canLoadMore = state.results.canLoadMore, onLoadMore = onLoadMore)
            val playback = LocalVideoPlayback.current
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                outcome.suggestion?.let { suggestion ->
                    item(key = "suggestion") { DidYouMean(suggestion, outcome.isCorrected, onSearch) }
                }
                if (state.results.items.isEmpty()) {
                    item(key = "empty") { MessageBlock(stringResource(R.string.search_no_results)) }
                }
                resultItems(state.results, playback, onOpenChannel, onOpenPlaylist)
                loadMoreFooter(state.results, onLoadMore)
            }
        }
    }
}

private fun LazyListScope.resultItems(
    results: RemoteList<SearchResult>,
    playback: VideoPlayback,
    onOpenChannel: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    items(results.items, key = { it.key() }) { result ->
        when (result) {
            is SearchResult.Video -> {
                VideoCard(
                    video = result.item.toCardData(),
                    onClick = { playback.play(listOf(result.item), 0) },
                    trailing = { VideoMenuButton(video = result.item, onOpenChannel = onOpenChannel) },
                )
            }

            is SearchResult.Channel -> {
                ChannelCard(result.item, onClick = { onOpenChannel(result.item.url) })
            }

            is SearchResult.Playlist -> {
                PlaylistCard(
                    name = result.item.name,
                    thumbnailUrl = result.item.thumbnailUrl,
                    uploaderName = result.item.uploaderName,
                    videoCount = result.item.videoCount,
                    onClick = { onOpenPlaylist(result.item.url) },
                )
            }
        }
    }
}

@Composable
private fun DidYouMean(
    suggestion: String,
    isCorrected: Boolean,
    onSearch: (String) -> Unit,
) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                stringResource(if (isCorrected) R.string.search_showing_results_for else R.string.search_did_you_mean),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { onSearch(suggestion) }) { Text(suggestion) }
    }
}

private val SearchFilter.label: Int
    get() =
        when (this) {
            SearchFilter.ALL -> R.string.search_filter_all
            SearchFilter.VIDEOS -> R.string.search_filter_videos
            SearchFilter.CHANNELS -> R.string.search_filter_channels
            SearchFilter.PLAYLISTS -> R.string.search_filter_playlists
        }

@Preview(showBackground = true)
@Composable
private fun SearchContentPreview() {
    SimplePipeTheme(dynamicColor = false) {
        SearchContent(
            state =
                SearchUiState(
                    query = "kurzgesagt",
                    suggestions =
                        listOf(
                            Suggestion("kurzgesagt", isHistory = true),
                            Suggestion("kurzgesagt black holes", false),
                        ),
                ),
            onQueryChange = {},
            onSearch = {},
            onForget = {},
            onFilterChange = {},
            onLoadMore = {},
            onBack = {},
            onOpenChannel = {},
            onOpenPlaylist = {},
        )
    }
}
