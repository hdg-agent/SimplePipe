package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index

/**
 * A video in the subscription feed, linked to the subscription it was fetched for.
 * Unsubscribing removes the links; the videos stay while history or playlists use them.
 */
@Entity(
    tableName = "feed_items",
    primaryKeys = ["subscription_id", "video_id"],
    foreignKeys = [
        ForeignKey(
            entity = SubscriptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscription_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["video_id"])],
)
data class FeedItemEntity(
    @ColumnInfo(name = "subscription_id")
    val subscriptionId: Long,
    @ColumnInfo(name = "video_id")
    val videoId: Long,
)
