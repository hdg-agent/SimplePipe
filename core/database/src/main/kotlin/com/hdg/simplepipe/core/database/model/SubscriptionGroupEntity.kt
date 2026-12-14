package com.hdg.simplepipe.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** A user-defined group of subscriptions, used to filter the feed. */
@Entity(
    tableName = "subscription_groups",
    indices = [Index(value = ["sort_order"])],
)
data class SubscriptionGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    /** Icon identifier; values match NewPipe's feed group icon ids for lossless round trips. */
    @ColumnInfo(name = "icon_id")
    val iconId: Int = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
)

@Entity(
    tableName = "subscription_group_members",
    primaryKeys = ["group_id", "subscription_id"],
    indices = [Index(value = ["subscription_id"])],
    foreignKeys = [
        ForeignKey(
            entity = SubscriptionGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SubscriptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscription_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SubscriptionGroupMemberEntity(
    @ColumnInfo(name = "group_id")
    val groupId: Long,
    @ColumnInfo(name = "subscription_id")
    val subscriptionId: Long,
)
