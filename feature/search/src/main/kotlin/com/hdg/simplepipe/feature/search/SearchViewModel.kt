package com.hdg.simplepipe.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.data.SearchRepository
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResult
import com.hdg.simplepipe.core.ui.RemoteList
import com.hdg.simplepipe.core.ui.RemotePager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A completion proposed while typing: a past query of the user's, or YouTube's. */
data class Suggestion(
    val text: String,
    val isHistory: Boolean,
)

/** The outcome of the submitted query. */
sealed interface SearchOutcome {
    /** Nothing submitted yet. */
    data object Idle : SearchOutcome

    data object Loading : SearchOutcome

    data class Failed(
        val error: ExtractionException,
    ) : SearchOutcome

    /** @property suggestion the query YouTube proposes instead; [isCorrected] when it already searched for it. */
    data class Results(
        val suggestion: String?,
        val isCorrected: Boolean,
    ) : SearchOutcome
}

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String? = null,
    val filter: SearchFilter = SearchFilter.ALL,
    val suggestions: List<Suggestion> = emptyList(),
    val outcome: SearchOutcome = SearchOutcome.Idle,
    val results: RemoteList<SearchResult> = RemoteList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: SearchRepository,
    youtube: YouTubeRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val submission = MutableStateFlow<String?>(null)
    private val filter = MutableStateFlow(SearchFilter.ALL)
    private val outcome = MutableStateFlow<SearchOutcome>(SearchOutcome.Idle)
    private val pager = RemotePager(viewModelScope, key = SearchResult::key, loadNext = youtube::nextPage)
    private var searchJob: Job? = null

    private val suggestions: Flow<List<Suggestion>> =
        query.flatMapLatest { text ->
            val history = repository.observeHistory(text, limit = HISTORY_SUGGESTIONS)
            val remote =
                if (text.isBlank()) {
                    flowOf(emptyList())
                } else {
                    // Typing cancels this flow, so only a pause in typing reaches YouTube.
                    flow {
                        emit(emptyList())
                        delay(SUGGESTION_DEBOUNCE_MILLIS)
                        emit(remoteSuggestions(text))
                    }
                }
            combine(history, remote) { past, youtube ->
                past.map { Suggestion(it, isHistory = true) } +
                    youtube.filterNot { it in past }.take(REMOTE_SUGGESTIONS).map { Suggestion(it, isHistory = false) }
            }
        }

    val uiState: StateFlow<SearchUiState> =
        combine(combine(query, filter, ::Pair), submission, suggestions, outcome, pager.state) {
            (query, filter),
            submission,
            suggestions,
            outcome,
            results,
            ->
            SearchUiState(
                query = query,
                submittedQuery = submission,
                filter = filter,
                suggestions = suggestions,
                outcome = outcome,
                results = results,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SearchUiState())

    fun onQueryChange(text: String) {
        query.value = text
    }

    fun search(text: String = query.value) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        query.value = trimmed
        run(trimmed, filter.value)
    }

    fun setFilter(value: SearchFilter) {
        filter.value = value
        submission.value?.let { submitted -> run(submitted, value) }
    }

    fun loadMore() = pager.loadMore()

    fun forget(suggestion: String) {
        viewModelScope.launch { repository.forget(suggestion) }
    }

    private fun run(
        text: String,
        filter: SearchFilter,
    ) {
        submission.value = text
        searchJob?.cancel()
        pager.reset()
        outcome.value = SearchOutcome.Loading
        searchJob =
            viewModelScope.launch {
                outcome.value =
                    try {
                        val results = repository.search(text, filter)
                        pager.reset(results.page)
                        SearchOutcome.Results(results.suggestion, results.isCorrected)
                    } catch (exception: ExtractionException) {
                        SearchOutcome.Failed(exception)
                    }
            }
    }

    /** Suggestions are a convenience: a failure only means none are shown. */
    private suspend fun remoteSuggestions(text: String): List<String> =
        try {
            repository.suggestions(text)
        } catch (_: ExtractionException) {
            emptyList()
        }

    private companion object {
        const val HISTORY_SUGGESTIONS = 4
        const val REMOTE_SUGGESTIONS = 8
        const val SUGGESTION_DEBOUNCE_MILLIS = 300L
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/** A stable identity for lists. */
internal fun SearchResult.key(): String =
    when (this) {
        is SearchResult.Video -> item.url
        is SearchResult.Channel -> item.url
        is SearchResult.Playlist -> item.url
    }
