package com.hdg.simplepipe.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.data.DownloadRepository
import com.hdg.simplepipe.core.data.FeedRepository
import com.hdg.simplepipe.core.data.HistoryRepository
import com.hdg.simplepipe.core.data.PlaylistRepository
import com.hdg.simplepipe.core.data.model.BookmarkedPlaylist
import com.hdg.simplepipe.core.data.model.Download
import com.hdg.simplepipe.core.data.model.HistoryEntry
import com.hdg.simplepipe.core.data.model.LocalPlaylist
import com.hdg.simplepipe.core.data.model.PlaylistEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

data class LibraryUiState(
    val playlists: List<LocalPlaylist> = emptyList(),
    val bookmarks: List<BookmarkedPlaylist> = emptyList(),
    /** Space the downloaded videos use. */
    val downloadedBytes: Long = 0,
    val isLoading: Boolean = true,
)

/** The Library tab: local playlists and bookmarked YouTube playlists. */
class LibraryViewModel(
    private val playlists: PlaylistRepository,
    downloads: DownloadRepository,
) : ViewModel() {
    val uiState: StateFlow<LibraryUiState> =
        combine(
            playlists.observePlaylists(),
            playlists.observeBookmarks(),
            downloads.observeTotalBytes(),
        ) { local, bookmarks, downloadedBytes ->
            LibraryUiState(local, bookmarks, downloadedBytes, isLoading = false)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LibraryUiState())

    fun create(name: String) = launch { playlists.create(name) }

    fun rename(
        id: Long,
        name: String,
    ) = launch { playlists.rename(id, name) }

    fun delete(id: Long) = launch { playlists.delete(id) }

    fun removeBookmark(id: Long) = launch { playlists.removeBookmark(id) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

data class LocalPlaylistUiState(
    /** Null once the playlist is deleted. */
    val name: String? = null,
    val entries: List<PlaylistEntry> = emptyList(),
    val isLoading: Boolean = true,
)

/** One local playlist and its videos. */
class LocalPlaylistViewModel(
    private val id: Long,
    private val playlists: PlaylistRepository,
    private val feed: FeedRepository,
) : ViewModel() {
    val uiState: StateFlow<LocalPlaylistUiState> =
        combine(playlists.observeName(id), playlists.observeEntries(id)) { name, entries ->
            LocalPlaylistUiState(name, entries, isLoading = false)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LocalPlaylistUiState())

    fun rename(name: String) = launch { playlists.rename(id, name) }

    fun remove(position: Int) = launch { playlists.removeAt(id, position) }

    fun move(
        from: Int,
        to: Int,
    ) = launch { playlists.move(id, from, to) }

    fun setWatched(
        videoId: Long,
        watched: Boolean,
    ) = launch { feed.setWatched(videoId, watched) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

data class HistoryUiState(
    val entries: List<HistoryEntry> = emptyList(),
    val canLoadMore: Boolean = false,
    val isLoading: Boolean = true,
)

/** The watch history, loaded [PAGE_SIZE] videos at a time. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val history: HistoryRepository,
    private val feed: FeedRepository,
) : ViewModel() {
    private val limit = MutableStateFlow(PAGE_SIZE)

    val uiState: StateFlow<HistoryUiState> =
        limit
            .flatMapLatest { limit ->
                history
                    .observeHistory(
                        limit,
                    ).map { HistoryUiState(it, canLoadMore = it.size >= limit, isLoading = false) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HistoryUiState())

    fun loadMore() {
        if (uiState.value.canLoadMore) limit.value += PAGE_SIZE
    }

    fun remove(videoId: Long) = launch { history.remove(videoId) }

    fun clear() = launch { history.clear() }

    fun setWatched(
        videoId: Long,
        watched: Boolean,
    ) = launch { feed.setWatched(videoId, watched) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val PAGE_SIZE = 100
    }
}

/** The downloaded videos, and those on their way. */
class DownloadsViewModel(
    private val repository: DownloadRepository,
) : ViewModel() {
    /** Null until the list is read. */
    val downloads: StateFlow<List<Download>?> =
        repository
            .observeDownloads()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun retry(videoId: Long) {
        viewModelScope.launch { repository.retry(videoId) }
    }

    fun delete(videoId: Long) {
        viewModelScope.launch { repository.delete(videoId) }
    }
}
