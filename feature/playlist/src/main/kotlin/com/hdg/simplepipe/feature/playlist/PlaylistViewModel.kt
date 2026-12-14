package com.hdg.simplepipe.feature.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.data.PlaylistRepository
import com.hdg.simplepipe.core.data.model.BookmarkedPlaylist
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.RemoteList
import com.hdg.simplepipe.core.ui.RemotePager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlaylistUiState(
    val playlist: Loadable<PlaylistDetails> = Loadable.Loading,
    val videos: RemoteList<VideoItem> = RemoteList(),
    /** The bookmark of this playlist, or null when it is not bookmarked. */
    val bookmark: BookmarkedPlaylist? = null,
)

class PlaylistViewModel(
    private val url: String,
    private val youtube: YouTubeRepository,
    private val playlists: PlaylistRepository,
) : ViewModel() {
    private val playlist = MutableStateFlow<Loadable<PlaylistDetails>>(Loadable.Loading)
    private val pager = RemotePager(viewModelScope, key = VideoItem::url, loadNext = youtube::nextPage)

    val uiState: StateFlow<PlaylistUiState> =
        combine(playlist, pager.state, playlists.observeBookmark(url), ::PlaylistUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PlaylistUiState())

    init {
        load()
    }

    fun load() {
        playlist.value = Loadable.Loading
        viewModelScope.launch {
            playlist.value =
                try {
                    val details = youtube.playlist(url)
                    pager.reset(details.videos)
                    // A bookmark shows what YouTube showed last.
                    playlists.refreshBookmark(details)
                    Loadable.Loaded(details)
                } catch (exception: ExtractionException) {
                    Loadable.Failed(exception)
                }
        }
    }

    fun loadMore() = pager.loadMore()

    fun toggleBookmark() {
        val details = (playlist.value as? Loadable.Loaded)?.value ?: return
        val bookmark = uiState.value.bookmark
        viewModelScope.launch {
            if (bookmark != null) playlists.removeBookmark(bookmark.id) else playlists.bookmark(details)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
