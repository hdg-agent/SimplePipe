package com.hdg.simplepipe.core.ui

import androidx.compose.runtime.Immutable
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PageCursor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Items read from YouTube page by page. */
@Immutable
data class RemoteList<out T>(
    val items: List<T> = emptyList(),
    val next: PageCursor<T>? = null,
    val isLoadingMore: Boolean = false,
    /** Why the last page failed to load; cleared by a retry. */
    val loadMoreError: ExtractionException? = null,
) {
    val canLoadMore: Boolean get() = next != null && !isLoadingMore && loadMoreError == null
}

/**
 * Holds a [RemoteList] for a ViewModel and loads its next pages in [scope] with [loadNext].
 * Items repeated across pages, which YouTube sometimes returns, are dropped by [key].
 */
class RemotePager<T>(
    private val scope: CoroutineScope,
    private val key: (T) -> Any,
    private val loadNext: suspend (PageCursor<T>) -> ListPage<T>,
) {
    private val mutableState = MutableStateFlow(RemoteList<T>())
    val state: StateFlow<RemoteList<T>> = mutableState.asStateFlow()
    private var job: Job? = null

    /** Starts over from [page], cancelling a page being loaded. */
    fun reset(page: ListPage<T> = ListPage.EMPTY) {
        job?.cancel()
        mutableState.value = RemoteList(items = page.items.distinctBy(key), next = page.next)
    }

    fun loadMore() {
        val current = mutableState.value
        val next = current.next
        if (next == null || current.isLoadingMore) return
        mutableState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
        job =
            scope.launch {
                try {
                    val page = loadNext(next)
                    mutableState.update { list ->
                        val known = list.items.mapTo(HashSet(), key)
                        list.copy(
                            items = list.items + page.items.filter { known.add(key(it)) },
                            next = page.next,
                            isLoadingMore = false,
                        )
                    }
                } catch (exception: ExtractionException) {
                    mutableState.update { it.copy(isLoadingMore = false, loadMoreError = exception) }
                }
            }
    }
}
