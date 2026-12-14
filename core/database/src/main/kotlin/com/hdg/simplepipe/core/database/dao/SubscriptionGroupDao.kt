package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import com.hdg.simplepipe.core.database.model.SubscriptionGroupEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupMemberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionGroupDao {
    @Query("SELECT * FROM subscription_groups ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<SubscriptionGroupEntity>>

    @Query("SELECT * FROM subscription_groups ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<SubscriptionGroupEntity>

    @Insert
    suspend fun insert(group: SubscriptionGroupEntity): Long

    @Update
    suspend fun update(group: SubscriptionGroupEntity)

    @Query("DELETE FROM subscription_groups WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMembers(members: List<SubscriptionGroupMemberEntity>)

    @Query("SELECT * FROM subscription_group_members")
    suspend fun getAllMembers(): List<SubscriptionGroupMemberEntity>

    @Query("SELECT * FROM subscription_group_members")
    fun observeAllMembers(): Flow<List<SubscriptionGroupMemberEntity>>

    @Query("SELECT subscription_id FROM subscription_group_members WHERE group_id = :groupId")
    fun observeMemberIds(groupId: Long): Flow<List<Long>>
}
