package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey

/**
 * When a subscription's feed was last fetched, and how. Dates are epoch milliseconds.
 *
 * A full refresh reads the channel's Videos tab page by page; a quick refresh reads its RSS
 * feed, which only lists the 15 latest uploads.
 */
@Entity(
    tableName = "subscription_refresh",
    foreignKeys = [
        ForeignKey(
            entity = SubscriptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscription_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SubscriptionRefreshEntity(
    @PrimaryKey
    @ColumnInfo(name = "subscription_id")
    val subscriptionId: Long,
    @ColumnInfo(name = "refreshed_at")
    val refreshedAt: Long? = null,
    @ColumnInfo(name = "full_refreshed_at")
    val fullRefreshedAt: Long? = null,
    /** Reason of the last failure, cleared by the next success. */
    @ColumnInfo(name = "error")
    val error: String? = null,
    @ColumnInfo(name = "error_at")
    val errorAt: Long? = null,
)
