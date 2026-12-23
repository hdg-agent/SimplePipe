package com.hdg.simplepipe.core.data

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.data.model.Subscription
import com.hdg.simplepipe.core.data.model.SubscriptionGroup
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupMemberEntity
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Local subscriptions and their groups. Subscribing reads the channel from YouTube. */
class SubscriptionRepository(
    private val database: SimplePipeDatabase,
    private val youtube: YouTubeRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    fun observeSubscriptions(): Flow<List<Subscription>> =
        combine(
            database.subscriptionDao().observeAll(),
            database.feedDao().observeRefreshStates(),
        ) { subscriptions, states ->
            val stateById = states.associateBy { it.subscriptionId }
            subscriptions.map { subscription ->
                val state = stateById[subscription.id]
                Subscription(
                    id = subscription.id,
                    url = subscription.url,
                    name = subscription.name,
                    avatarUrl = subscription.avatarUrl,
                    subscriberCount = subscription.subscriberCount,
                    refreshedAt = state?.refreshedAt,
                    refreshError = state?.error,
                )
            }
        }

    fun observeCount(): Flow<Int> = database.subscriptionDao().observeCount()

    fun observeGroups(): Flow<List<SubscriptionGroup>> {
        val dao = database.subscriptionGroupDao()
        return combine(dao.observeAll(), dao.observeAllMembers()) { groups, members ->
            val membersByGroup = members.groupBy({ it.groupId }, { it.subscriptionId })
            groups.map { group ->
                SubscriptionGroup(
                    id = group.id,
                    name = group.name,
                    iconId = group.iconId,
                    subscriptionIds = membersByGroup[group.id].orEmpty().toSet(),
                )
            }
        }
    }

    /**
     * Subscribes to the channel at [url], read from YouTube, and returns the subscription id.
     * Subscribing twice keeps the first subscription.
     */
    suspend fun subscribe(url: String): Long = subscribe(youtube.channel(url))

    /** Subscribes to [channel], already read from YouTube, and returns the subscription id. */
    suspend fun subscribe(channel: ChannelDetails): Long {
        val dao = database.subscriptionDao()
        dao.getByUrl(channel.url)?.let { return it.id }
        return dao.insert(
            SubscriptionEntity(
                url = channel.url,
                name = channel.name,
                avatarUrl = channel.avatarUrl,
                description = channel.description,
                subscriberCount = channel.subscriberCount,
                subscribedAt = now(),
            ),
        )
    }

    /** The id of the subscription to the channel at [url], or null when not subscribed. */
    fun observeSubscriptionId(url: String): Flow<Long?> = database.subscriptionDao().observeByUrl(url).map { it?.id }

    /**
     * Removes the subscription with its feed links and group memberships, and the videos known
     * only through them: those with a state, in the history or in a playlist are kept.
     */
    suspend fun unsubscribe(id: Long) {
        database.withWriteTransaction {
            database.feedDao().deleteVideosOnlyIn(id)
            database.subscriptionDao().delete(id)
        }
    }

    suspend fun createGroup(
        name: String,
        iconId: Int,
        subscriptionIds: Set<Long>,
    ): Long {
        val dao = database.subscriptionGroupDao()
        val sortOrder = (dao.getAll().maxOfOrNull { it.sortOrder } ?: -1) + 1
        val id = dao.insert(SubscriptionGroupEntity(name = name, iconId = iconId, sortOrder = sortOrder))
        dao.insertMembers(subscriptionIds.map { SubscriptionGroupMemberEntity(groupId = id, subscriptionId = it) })
        return id
    }

    suspend fun deleteGroup(id: Long) = database.subscriptionGroupDao().delete(id)
}
