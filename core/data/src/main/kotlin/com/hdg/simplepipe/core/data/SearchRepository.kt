package com.hdg.simplepipe.core.data

import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.SearchHistoryEntity
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** YouTube search, with the user's past queries stored locally. */
class SearchRepository(
    private val database: SimplePipeDatabase,
    private val youtube: YouTubeRepository,
    /** Whether new queries are stored. */
    private val rememberQueries: suspend () -> Boolean = { true },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao = database.searchHistoryDao()

    /** Searches YouTube and remembers [query], unless disabled. */
    suspend fun search(
        query: String,
        filter: SearchFilter,
    ): SearchResults {
        val trimmed = query.trim()
        remember(trimmed)
        return youtube.search(trimmed, filter)
    }

    /** Past queries starting with [prefix] (all when blank), most recent first. */
    fun observeHistory(
        prefix: String,
        limit: Int,
    ): Flow<List<String>> =
        dao.observeMatching(prefix.trim().escapeLike(), limit).map { entries ->
            entries.map { it.query }
        }

    /** YouTube's completions for [query]. */
    suspend fun suggestions(query: String): List<String> = youtube.searchSuggestions(query.trim())

    suspend fun forget(query: String) = dao.delete(query)

    suspend fun clearHistory() = dao.clear()

    private suspend fun remember(query: String) {
        if (query.isEmpty() || !rememberQueries()) return
        val searchedAt = now()
        if (dao.insert(SearchHistoryEntity(query = query, searchedAt = searchedAt)) == -1L) dao.touch(query, searchedAt)
    }

    private fun String.escapeLike(): String = replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
