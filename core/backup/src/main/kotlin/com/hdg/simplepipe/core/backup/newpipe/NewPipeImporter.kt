package com.hdg.simplepipe.core.backup.newpipe

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.backup.ImportReport
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.PlaylistEntity
import com.hdg.simplepipe.core.database.model.PlaylistItemEntity
import com.hdg.simplepipe.core.database.model.RemotePlaylistEntity
import com.hdg.simplepipe.core.database.model.SearchHistoryEntity
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupMemberEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import com.hdg.simplepipe.core.database.model.VideoStateEntity
import com.hdg.simplepipe.core.database.model.WatchHistoryEntity

/**
 * Merges NewPipe data into the SimplePipe database, in one transaction.
 *
 * Merge rules, so that importing the same backup twice changes nothing:
 * - only YouTube items are imported; others are counted as skipped;
 * - subscriptions, videos, bookmarked playlists and searches are matched by URL or query, and
 *   existing ones are kept as they are;
 * - a video becomes watched if NewPipe considered it finished, with no resume position; an
 *   existing watched flag is never cleared, and an existing resume position is kept;
 * - a local playlist is skipped when one with the same name and the same videos exists;
 * - a group with the same name as an existing one receives the imported members.
 */
internal class NewPipeImporter(
    private val database: SimplePipeDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun import(data: NewPipeData): ImportReport =
        database.withWriteTransaction {
            val timestamp = now()
            val (subscriptionIds, subscriptions) = importSubscriptions(data.subscriptions, timestamp)
            val (videoIds, videos) = importVideos(data.streams)
            val watched = importStates(data, videoIds, timestamp)
            val history = importHistory(data.streamHistory, videoIds)
            val playlists = importPlaylists(data, videoIds)
            ImportReport(
                subscriptions = subscriptions,
                videos = videos,
                watchedVideos = watched,
                historyEntries = history,
                playlists = playlists.first,
                playlistItemsSkipped = playlists.second,
                remotePlaylists = importRemotePlaylists(data.remotePlaylists),
                subscriptionGroups = importGroups(data, subscriptionIds),
                searches = importSearches(data.searches),
            )
        }

    /** Imports NewPipe's subscriptions JSON export. */
    suspend fun importSubscriptions(file: NewPipeSubscriptionsFile): ImportReport =
        database.withWriteTransaction {
            val subscriptions =
                file.subscriptions.mapIndexed { index, item ->
                    NewPipeData.Subscription(
                        uid = index.toLong(),
                        serviceId = item.serviceId,
                        url = item.url,
                        name = item.name,
                        avatarUrl = null,
                        subscriberCount = null,
                        description = null,
                        notificationMode = 0,
                    )
                }
            ImportReport(subscriptions = importSubscriptions(subscriptions, now()).second)
        }

    private suspend fun importSubscriptions(
        subscriptions: List<NewPipeData.Subscription>,
        timestamp: Long,
    ): Pair<Map<Long, Long>, ImportReport.Count> {
        val dao = database.subscriptionDao()
        val ids = mutableMapOf<Long, Long>()
        var count = ImportReport.Count()
        for (subscription in subscriptions) {
            val url = subscription.url
            if (subscription.serviceId != YOUTUBE_SERVICE_ID || url.isNullOrBlank()) {
                count = count.copy(skippedOtherServices = count.skippedOtherServices + 1)
                continue
            }
            val existing = dao.getByUrl(url)
            if (existing != null) {
                ids[subscription.uid] = existing.id
                count = count.copy(alreadyPresent = count.alreadyPresent + 1)
                continue
            }
            ids[subscription.uid] =
                dao.insert(
                    SubscriptionEntity(
                        url = url,
                        name = subscription.name?.takeIf { it.isNotBlank() } ?: url,
                        avatarUrl = subscription.avatarUrl,
                        description = subscription.description,
                        subscriberCount = subscription.subscriberCount,
                        subscribedAt = timestamp,
                        notificationsEnabled = subscription.notificationMode != 0,
                    ),
                )
            count = count.copy(imported = count.imported + 1)
        }
        return ids to count
    }

    private suspend fun importVideos(
        streams: List<NewPipeData.Stream>,
    ): Pair<Map<Long, ImportedVideo>, ImportReport.Count> {
        val dao = database.videoDao()
        val videos = mutableMapOf<Long, ImportedVideo>()
        var count = ImportReport.Count()
        for (stream in streams) {
            if (stream.serviceId != YOUTUBE_SERVICE_ID) {
                count = count.copy(skippedOtherServices = count.skippedOtherServices + 1)
                continue
            }
            val existing = dao.getByUrl(stream.url)
            val id =
                if (existing != null) {
                    count = count.copy(alreadyPresent = count.alreadyPresent + 1)
                    existing.id
                } else {
                    count = count.copy(imported = count.imported + 1)
                    dao.upsertByUrl(stream.toVideo())
                }
            videos[stream.uid] = ImportedVideo(id, stream.durationSeconds)
        }
        return videos to count
    }

    private suspend fun importStates(
        data: NewPipeData,
        videos: Map<Long, ImportedVideo>,
        timestamp: Long,
    ): Int {
        val dao = database.videoStateDao()
        var watched = 0
        for (state in data.streamStates) {
            val video = videos[state.streamId] ?: continue
            val finished = isFinishedInNewPipe(state.progressMillis, video.durationSeconds)
            if (finished) watched++
            val existing = dao.get(video.id)
            when {
                existing == null -> {
                    dao.upsert(
                        VideoStateEntity(
                            videoId = video.id,
                            watched = finished,
                            // A finished video restarts from the beginning, as in NewPipe.
                            positionMs = if (finished) 0 else state.progressMillis,
                            updatedAt = timestamp,
                        ),
                    )
                }

                finished && !existing.watched -> {
                    dao.upsert(existing.copy(watched = true, updatedAt = timestamp))
                }
            }
        }
        return watched
    }

    private suspend fun importHistory(
        history: List<NewPipeData.StreamHistory>,
        videos: Map<Long, ImportedVideo>,
    ): Int {
        val entries =
            history.mapNotNull { entry ->
                videos[entry.streamId]?.let {
                    WatchHistoryEntity(videoId = it.id, watchedAt = entry.accessDate, repeatCount = entry.repeatCount)
                }
            }
        database.watchHistoryDao().insertAll(entries)
        return entries.size
    }

    /** Returns the playlist count and the number of non-YouTube items left out. */
    private suspend fun importPlaylists(
        data: NewPipeData,
        videos: Map<Long, ImportedVideo>,
    ): Pair<ImportReport.Count, Int> {
        val dao = database.playlistDao()
        val existing =
            dao
                .getAll()
                .map { playlist ->
                    playlist.name to dao.getItems(playlist.id).map { it.videoId }
                }.toSet()
        val itemsByPlaylist = data.playlistItems.groupBy { it.playlistId }
        var count = ImportReport.Count()
        var skippedItems = 0
        for (playlist in data.playlists) {
            val items = itemsByPlaylist[playlist.uid].orEmpty().sortedBy { it.joinIndex }
            val videoIds = items.mapNotNull { videos[it.streamId]?.id }
            skippedItems += items.size - videoIds.size
            val name = playlist.name?.takeIf { it.isNotBlank() } ?: DEFAULT_PLAYLIST_NAME
            if ((name to videoIds) in existing) {
                count = count.copy(alreadyPresent = count.alreadyPresent + 1)
                continue
            }
            val id =
                dao.insert(
                    PlaylistEntity(
                        name = name,
                        thumbnailVideoId = videos[playlist.thumbnailStreamId]?.id,
                        isThumbnailPermanent = playlist.isThumbnailPermanent,
                        displayIndex = playlist.displayIndex,
                    ),
                )
            dao.insertItems(videoIds.mapIndexed { position, videoId -> PlaylistItemEntity(id, position, videoId) })
            count = count.copy(imported = count.imported + 1)
        }
        return count to skippedItems
    }

    private suspend fun importRemotePlaylists(playlists: List<NewPipeData.RemotePlaylist>): ImportReport.Count {
        val dao = database.remotePlaylistDao()
        var count = ImportReport.Count()
        for (playlist in playlists) {
            val url = playlist.url
            if (playlist.serviceId != YOUTUBE_SERVICE_ID || url.isNullOrBlank()) {
                count = count.copy(skippedOtherServices = count.skippedOtherServices + 1)
                continue
            }
            val id =
                dao.insert(
                    RemotePlaylistEntity(
                        url = url,
                        name = playlist.name,
                        thumbnailUrl = playlist.thumbnailUrl,
                        uploader = playlist.uploader,
                        streamCount = playlist.streamCount,
                        displayIndex = playlist.displayIndex,
                    ),
                )
            count =
                if (id == -1L) {
                    count.copy(alreadyPresent = count.alreadyPresent + 1)
                } else {
                    count.copy(imported = count.imported + 1)
                }
        }
        return count
    }

    private suspend fun importGroups(
        data: NewPipeData,
        subscriptions: Map<Long, Long>,
    ): ImportReport.Count {
        val dao = database.subscriptionGroupDao()
        val existing = dao.getAll().associateBy { it.name }
        val membersByGroup = data.feedGroupMembers.groupBy { it.groupId }
        var count = ImportReport.Count()
        for (group in data.feedGroups) {
            val id =
                existing[group.name]?.id?.also {
                    count = count.copy(alreadyPresent = count.alreadyPresent + 1)
                } ?: dao
                    .insert(
                        SubscriptionGroupEntity(name = group.name, iconId = group.iconId, sortOrder = group.sortOrder),
                    ).also { count = count.copy(imported = count.imported + 1) }
            dao.insertMembers(
                membersByGroup[group.uid].orEmpty().mapNotNull { member ->
                    subscriptions[member.subscriptionId]?.let {
                        SubscriptionGroupMemberEntity(
                            groupId = id,
                            subscriptionId = it,
                        )
                    }
                },
            )
        }
        return count
    }

    private suspend fun importSearches(searches: List<NewPipeData.Search>): ImportReport.Count {
        val dao = database.searchHistoryDao()
        var count = ImportReport.Count()
        for (search in searches) {
            val query = search.search?.trim()
            if (search.serviceId != YOUTUBE_SERVICE_ID || query.isNullOrEmpty()) {
                count = count.copy(skippedOtherServices = count.skippedOtherServices + 1)
                continue
            }
            val searchedAt = search.creationDate ?: 0
            if (dao.insert(SearchHistoryEntity(query = query, searchedAt = searchedAt)) == -1L) {
                dao.touch(query, searchedAt)
                count = count.copy(alreadyPresent = count.alreadyPresent + 1)
            } else {
                count = count.copy(imported = count.imported + 1)
            }
        }
        return count
    }

    private data class ImportedVideo(
        val id: Long,
        val durationSeconds: Long,
    )

    private fun NewPipeData.Stream.toVideo() =
        VideoEntity(
            url = url,
            title = title,
            streamType = streamType,
            durationSeconds = durationSeconds,
            uploaderName = uploader,
            uploaderUrl = uploaderUrl,
            thumbnailUrl = thumbnailUrl,
            viewCount = viewCount,
            uploadDate = uploadDate,
            isUploadDateApproximation = isUploadDateApproximation,
            textualUploadDate = textualUploadDate,
        )

    private companion object {
        const val DEFAULT_PLAYLIST_NAME = "Playlist"
    }
}
