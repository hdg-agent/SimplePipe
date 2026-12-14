package com.hdg.simplepipe.core.backup.newpipe

import androidx.room3.withWriteTransaction
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import com.hdg.simplepipe.core.database.model.VideoStateEntity

/**
 * Converts the SimplePipe database into NewPipe's model, so that NewPipe can import it.
 *
 * NewPipe has no watched flag: a watched video is exported with its progress at the end, which
 * NewPipe shows as finished. NewPipe ids are SimplePipe ids, and every item is a YouTube item.
 */
internal class NewPipeExporter(
    private val database: SimplePipeDatabase,
) {
    /** Reads everything in one transaction, so that the export is a consistent snapshot. */
    suspend fun export(): NewPipeData =
        database.withWriteTransaction {
            val videos = database.videoDao().getAll()
            val durations = videos.associate { it.id to it.durationSeconds }
            val groupDao = database.subscriptionGroupDao()
            val playlistDao = database.playlistDao()
            NewPipeData(
                subscriptions =
                    database.subscriptionDao().getAll().map {
                        NewPipeData.Subscription(
                            uid = it.id,
                            serviceId = YOUTUBE_SERVICE_ID,
                            url = it.url,
                            name = it.name,
                            avatarUrl = it.avatarUrl,
                            subscriberCount = it.subscriberCount,
                            description = it.description,
                            notificationMode = it.notificationMode(),
                        )
                    },
                streams = videos.map { it.toStream() },
                streamStates =
                    database.videoStateDao().getAll().mapNotNull { state ->
                        durations[state.videoId]?.let { state.toStreamState(it) }?.takeIf { it.progressMillis > 0 }
                    },
                streamHistory =
                    database.watchHistoryDao().getAll().map {
                        NewPipeData.StreamHistory(
                            streamId = it.videoId,
                            accessDate = it.watchedAt,
                            repeatCount = it.repeatCount,
                        )
                    },
                playlists =
                    playlistDao.getAll().map {
                        NewPipeData.Playlist(
                            uid = it.id,
                            name = it.name,
                            isThumbnailPermanent = it.isThumbnailPermanent,
                            thumbnailStreamId = it.thumbnailVideoId ?: NO_THUMBNAIL_STREAM,
                            displayIndex = it.displayIndex,
                        )
                    },
                playlistItems =
                    playlistDao.getAllItems().map {
                        NewPipeData.PlaylistItem(
                            playlistId = it.playlistId,
                            streamId = it.videoId,
                            joinIndex = it.position,
                        )
                    },
                remotePlaylists =
                    database.remotePlaylistDao().getAll().map {
                        NewPipeData.RemotePlaylist(
                            uid = it.id,
                            serviceId = YOUTUBE_SERVICE_ID,
                            name = it.name,
                            url = it.url,
                            thumbnailUrl = it.thumbnailUrl,
                            uploader = it.uploader,
                            displayIndex = it.displayIndex,
                            streamCount = it.streamCount,
                        )
                    },
                feedGroups =
                    groupDao.getAll().map {
                        NewPipeData.FeedGroup(uid = it.id, name = it.name, iconId = it.iconId, sortOrder = it.sortOrder)
                    },
                feedGroupMembers =
                    groupDao.getAllMembers().map {
                        NewPipeData.FeedGroupMember(groupId = it.groupId, subscriptionId = it.subscriptionId)
                    },
                searches =
                    database.searchHistoryDao().getAll().map {
                        NewPipeData.Search(
                            id = it.id,
                            serviceId = YOUTUBE_SERVICE_ID,
                            search = it.query,
                            creationDate = it.searchedAt,
                        )
                    },
            )
        }

    /** Builds NewPipe's subscriptions JSON export. */
    suspend fun exportSubscriptions(
        appVersion: String,
        appVersionCode: Int,
    ): NewPipeSubscriptionsFile =
        NewPipeSubscriptionsFile(
            appVersion = appVersion,
            appVersionInt = appVersionCode,
            subscriptions =
                database.subscriptionDao().getAll().map {
                    NewPipeSubscriptionsFile.Item(serviceId = YOUTUBE_SERVICE_ID, url = it.url, name = it.name)
                },
        )

    private fun VideoEntity.toStream() =
        NewPipeData.Stream(
            uid = id,
            serviceId = YOUTUBE_SERVICE_ID,
            url = url,
            title = title,
            streamType = streamType,
            durationSeconds = durationSeconds,
            uploader = uploaderName,
            uploaderUrl = uploaderUrl,
            thumbnailUrl = thumbnailUrl,
            viewCount = viewCount,
            textualUploadDate = textualUploadDate,
            uploadDate = uploadDate,
            isUploadDateApproximation = isUploadDateApproximation,
        )

    private fun SubscriptionEntity.notificationMode() =
        if (notificationsEnabled) NOTIFICATION_MODE_ENABLED else NOTIFICATION_MODE_DISABLED

    /** A watched video with a known duration is exported as fully played. */
    private fun VideoStateEntity.toStreamState(durationSeconds: Long) =
        NewPipeData.StreamState(
            streamId = videoId,
            progressMillis = if (watched && durationSeconds > 0) durationSeconds * MILLIS_PER_SECOND else positionMs,
        )

    private companion object {
        const val NO_THUMBNAIL_STREAM = -1L
        const val NOTIFICATION_MODE_DISABLED = 0
        const val NOTIFICATION_MODE_ENABLED = 1
        const val MILLIS_PER_SECOND = 1000L
    }
}
