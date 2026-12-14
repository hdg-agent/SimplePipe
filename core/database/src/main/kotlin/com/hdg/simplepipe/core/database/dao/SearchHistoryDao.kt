package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.hdg.simplepipe.core.database.model.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searched_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history ORDER BY searched_at DESC")
    suspend fun getAll(): List<SearchHistoryEntity>

    @Upsert
    suspend fun upsertAll(entries: List<SearchHistoryEntity>)

    @Query("DELETE FROM search_history")
    suspend fun clear()
}
