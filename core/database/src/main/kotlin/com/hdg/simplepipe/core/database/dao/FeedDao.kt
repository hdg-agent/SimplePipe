package com.hdg.simplepipe.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Upsert
import com.hdg.simplepipe.core.database.model.FeedItemEntity
import com.hdg.simplepipe.core.database.model.FeedVideo
import com.hdg.simplepipe.core.database.model.SubscriptionRefreshEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedDao {
    /**
     * Feed videos, most recent first.
     *
     * @param groupId only subscriptions of this group, or all when null.
     * @param watched only watched (true) or unwatched (false) videos, or both when null.
     * @param includeShorts whether YouTube Shorts are listed.
     * @param limit maximum number of videos; the UI raises it while scrolling.
     */
    @Query(
        """
        SELECT v.*, COALESCE(s.watched, 0) AS watched, COALESCE(s.position_ms, 0) AS position_ms
        FROM videos v
        LEFT JOIN video_states s ON s.video_id = v.id
        WHERE v.id IN (
            SELECT f.video_id FROM feed_items f
            WHERE :groupId IS NULL OR f.subscription_id IN (
                SELECT m.subscription_id FROM subscription_group_members m WHERE m.group_id = :groupId
            )
        )
        AND (:watched IS NULL OR COALESCE(s.watched, 0) = :watched)
        AND (:includeShorts OR v.is_short = 0)
        ORDER BY v.upload_date IS NULL, v.upload_date DESC, v.id DESC
        LIMIT :limit
        """,
    )
    fun observeFeed(
        groupId: Long?,
        watched: Boolean?,
        includeShorts: Boolean,
        limit: Int,
    ): Flow<List<FeedVideo>>

    @Query(
        """
        SELECT COUNT(*) FROM feed_items f
        LEFT JOIN video_states s ON s.video_id = f.video_id
        WHERE COALESCE(s.watched, 0) = 0
        """,
    )
    fun observeUnwatchedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItems(items: List<FeedItemEntity>)

    @Query("SELECT * FROM subscription_refresh")
    suspend fun getRefreshStates(): List<SubscriptionRefreshEntity>

    @Query("SELECT * FROM subscription_refresh")
    fun observeRefreshStates(): Flow<List<SubscriptionRefreshEntity>>

    @Upsert
    suspend fun upsertRefreshState(state: SubscriptionRefreshEntity)

    /**
     * Removes feed links to videos uploaded before [before] that nothing else uses, then those
     * videos. Keeps videos with a state, a history entry or a playlist entry.
     */
    @Query(
        """
        DELETE FROM videos WHERE upload_date < :before
        AND id IN (SELECT video_id FROM feed_items)
        AND id NOT IN (SELECT video_id FROM video_states)
        AND id NOT IN (SELECT video_id FROM watch_history)
        AND id NOT IN (SELECT video_id FROM playlist_items)
        AND id NOT IN (SELECT thumbnail_video_id FROM playlists WHERE thumbnail_video_id IS NOT NULL)
        """,
    )
    suspend fun deleteOldFeedVideos(before: Long): Int
}
