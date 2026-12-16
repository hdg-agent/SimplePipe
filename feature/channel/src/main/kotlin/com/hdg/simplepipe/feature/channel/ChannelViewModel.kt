package com.hdg.simplepipe.feature.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.data.PlaybackRepository
import com.hdg.simplepipe.core.data.SubscriptionRepository
import com.hdg.simplepipe.core.data.model.VideoState
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.RemoteList
import com.hdg.simplepipe.core.ui.RemotePager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChannelUiState(
    val channel: Loadable<ChannelDetails> = Loadable.Loading,
    val videos: RemoteList<VideoItem> = RemoteList(),
    /** The subscription to this channel, or null when not subscribed. */
    val subscriptionId: Long? = null,
    val isChangingSubscription: Boolean = false,
    /** The user's state for the listed videos that were watched or started, by URL. */
    val videoStates: Map<String, VideoState> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChannelViewModel(
    private val url: String,
    private val youtube: YouTubeRepository,
    private val subscriptions: SubscriptionRepository,
    private val refreshScheduler: FeedRefreshScheduler,
    playback: PlaybackRepository,
) : ViewModel() {
    private val channel = MutableStateFlow<Loadable<ChannelDetails>>(Loadable.Loading)
    private val changingSubscription = MutableStateFlow(false)
    private val pager = RemotePager(viewModelScope, key = VideoItem::url, loadNext = youtube::nextPage)

    private val videoStates =
        pager.state
            .map { list -> list.items.map(VideoItem::url) }
            .distinctUntilChanged()
            .flatMapLatest(playback::observeStates)

    val uiState: StateFlow<ChannelUiState> =
        combine(
            channel,
            pager.state,
            subscriptions.observeSubscriptionId(url),
            changingSubscription,
            ::ChannelUiState,
        ).combine(videoStates) { state, states -> state.copy(videoStates = states) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ChannelUiState())

    init {
        load()
    }

    fun load() {
        channel.value = Loadable.Loading
        viewModelScope.launch {
            channel.value =
                try {
                    youtube.channel(url).also { pager.reset(it.videos) }.let { Loadable.Loaded(it) }
                } catch (exception: ExtractionException) {
                    Loadable.Failed(exception)
                }
        }
    }

    fun loadMore() = pager.loadMore()

    /** Subscribes to the loaded channel, then refreshes the feed to show its videos. */
    fun subscribe() {
        val details = (channel.value as? Loadable.Loaded)?.value ?: return
        changeSubscription {
            subscriptions.subscribe(details)
            refreshScheduler.refreshNow()
        }
    }

    fun unsubscribe() {
        val id = uiState.value.subscriptionId ?: return
        changeSubscription { subscriptions.unsubscribe(id) }
    }

    private fun changeSubscription(change: suspend () -> Unit) {
        if (changingSubscription.value) return
        changingSubscription.value = true
        viewModelScope.launch {
            try {
                change()
            } finally {
                changingSubscription.value = false
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
