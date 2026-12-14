package com.hdg.simplepipe.core.extractor.model

/**
 * A page of a list that YouTube paginates.
 *
 * @property next loads the following page through
 *   [YouTubeRepository.nextPage][com.hdg.simplepipe.core.extractor.YouTubeRepository.nextPage];
 *   null on the last page.
 */
data class ListPage<out T>(
    val items: List<T>,
    val next: PageCursor<T>?,
) {
    companion object {
        val EMPTY: ListPage<Nothing> = ListPage(emptyList(), null)
    }
}

/**
 * Opaque position in a paginated list. It lives in memory only: after process death, the list
 * is loaded again from its first page.
 */
class PageCursor<out T> internal constructor(
    internal val load: () -> ListPage<T>,
)
