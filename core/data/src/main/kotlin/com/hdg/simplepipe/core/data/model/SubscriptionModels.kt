package com.hdg.simplepipe.core.data.model

data class Subscription(
    val id: Long,
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val subscriberCount: Long?,
    /** Epoch milliseconds of the last successful refresh, if any. */
    val refreshedAt: Long?,
    /** Reason of the last failed refresh, cleared by the next success. */
    val refreshError: String?,
)

data class SubscriptionGroup(
    val id: Long,
    val name: String,
    val iconId: Int,
    val subscriptionIds: Set<Long>,
)
