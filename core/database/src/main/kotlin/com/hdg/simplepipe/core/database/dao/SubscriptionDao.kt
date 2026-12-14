package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<SubscriptionEntity>

    @Query("SELECT COUNT(*) FROM subscriptions")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM subscriptions WHERE url = :url")
    fun observeByUrl(url: String): Flow<SubscriptionEntity?>

    @Query("SELECT * FROM subscriptions WHERE url = :url")
    suspend fun getByUrl(url: String): SubscriptionEntity?

    /** Inserts [subscription] unless its URL is already subscribed; returns its id or -1. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(subscription: SubscriptionEntity): Long

    @Update
    suspend fun update(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun delete(id: Long)
}
