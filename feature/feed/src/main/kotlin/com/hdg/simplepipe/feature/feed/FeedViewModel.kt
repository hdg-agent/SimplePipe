package com.hdg.simplepipe.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.data.FeedRepository
import com.hdg.simplepipe.core.data.SubscriptionRepository
import com.hdg.simplepipe.core.data.model.FeedFilter
import com.hdg.simplepipe.core.data.model.RefreshProgress
import com.hdg.simplepipe.core.data.model.SubscriptionGroup
import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.data.model.WatchedFilter
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedUiState(
    val filter: FeedFilter = FeedFilter(),
    val entries: List<VideoEntry> = emptyList(),
    val groups: List<SubscriptionGroup> = emptyList(),
    val hasSubscriptions: Boolean = true,
    /** Progress of the running refresh, or null when none runs. */
    val refresh: RefreshProgress? = null,
    val canLoadMore: Boolean = false,
    val isLoading: Boolean = true,
)

/** One-off events for the screen to show, such as a snackbar. */
sealed interface FeedMessage {
    data class Refreshed(
        val newVideos: Int,
        val failures: Int,
        /** YouTube rate limited the refresh, which stopped early or did not start. */
        val rateLimited: Boolean = false,
        /** The connection is missing or was lost. */
        val offline: Boolean = false,
    ) : FeedMessage
}

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel(
    private val feedRepository: FeedRepository,
    subscriptionRepository: SubscriptionRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val chosenFilter = MutableStateFlow(FeedFilter())

    /** The filter chosen on the screen, with whether Shorts are listed from the settings. */
    private val filter =
        combine(chosenFilter, settingsRepository.settings.map { it.feedShowShorts }.distinctUntilChanged()) {
            filter,
            showShorts,
            ->
            filter.copy(includeShorts = showShorts)
        }
    private val limit = MutableStateFlow(PAGE_SIZE)
    private val messageChannel = Channel<FeedMessage>(Channel.BUFFERED)

    val messages: Flow<FeedMessage> = messageChannel.receiveAsFlow()

    /** Entries with the limit they were loaded with. */
    private val entries =
        combine(filter, limit, ::Pair).flatMapLatest { (filter, limit) ->
            feedRepository.observeFeed(filter, limit).map { it to limit }
        }

    val uiState: StateFlow<FeedUiState> =
        combine(
            filter,
            entries,
            subscriptionRepository.observeGroups(),
            subscriptionRepository.observeCount(),
            feedRepository.refreshProgress,
        ) { filter, (entries, limit), groups, subscriptionCount, refresh ->
            FeedUiState(
                filter = filter,
                entries = entries,
                groups = groups,
                hasSubscriptions = subscriptionCount > 0,
                refresh = refresh,
                canLoadMore = entries.size >= limit,
                isLoading = false,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), FeedUiState())

    fun setWatchedFilter(watched: WatchedFilter) = updateFilter { it.copy(watched = watched) }

    fun setGroup(groupId: Long?) = updateFilter { it.copy(groupId = groupId) }

    /** Shows more videos; called when the list nears its end. */
    fun loadMore() {
        if (uiState.value.canLoadMore) limit.update { it + PAGE_SIZE }
    }

    fun setWatched(
        videoId: Long,
        watched: Boolean,
    ) {
        viewModelScope.launch { feedRepository.setWatched(videoId, watched) }
    }

    /** Refreshes the subscriptions of the selected group, or all of them. */
    fun refresh() {
        viewModelScope.launch {
            val report = feedRepository.refresh(chosenFilter.value.groupId)
            messageChannel.send(
                FeedMessage.Refreshed(
                    newVideos = report.newVideos,
                    failures = report.failures.size,
                    rateLimited = report.rateLimited,
                    offline = report.offline,
                ),
            )
        }
    }

    private fun updateFilter(transform: (FeedFilter) -> FeedFilter) {
        chosenFilter.update(transform)
        limit.value = PAGE_SIZE
    }

    private companion object {
        const val PAGE_SIZE = 60
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
