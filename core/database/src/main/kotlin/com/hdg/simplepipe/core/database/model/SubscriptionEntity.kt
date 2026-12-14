package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** A YouTube channel the user is subscribed to. */
@Entity(
    tableName = "subscriptions",
    indices = [Index(value = ["url"], unique = true)],
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Canonical channel URL, as returned by NewPipe Extractor. */
    val url: String,
    val name: String,
    @ColumnInfo(name = "avatar_url")
    val avatarUrl: String? = null,
    val description: String? = null,
    @ColumnInfo(name = "subscriber_count")
    val subscriberCount: Long? = null,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "subscribed_at")
    val subscribedAt: Long,
    @ColumnInfo(name = "notifications_enabled")
    val notificationsEnabled: Boolean = false,
)
