package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.hdg.simplepipe.core.database.model.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searched_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history ORDER BY searched_at DESC")
    suspend fun getAll(): List<SearchHistoryEntity>

    /** Inserts [entry] unless its query exists; returns its id or -1. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: SearchHistoryEntity): Long

    /** Moves an existing query's date forward to [searchedAt] if it is more recent. */
    @Query("UPDATE search_history SET searched_at = MAX(searched_at, :searchedAt) WHERE query = :query")
    suspend fun touch(
        query: String,
        searchedAt: Long,
    )

    @Query("DELETE FROM search_history")
    suspend fun clear()
}
