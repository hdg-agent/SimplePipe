package com.hdg.simplepipe.core.backup.newpipe

import androidx.sqlite.SQLiteConnection
import com.hdg.simplepipe.core.backup.sql.execute
import com.hdg.simplepipe.core.backup.sql.transaction

/** Writes [NewPipeData] into an empty database as NewPipe's schema version 9. */
internal object NewPipeDatabaseWriter {
    fun write(
        connection: SQLiteConnection,
        data: NewPipeData,
    ) {
        connection.transaction {
            NEWPIPE_V9_CREATE_STATEMENTS.forEach { connection.execute(it) }
            data.subscriptions.forEach {
                connection.execute(
                    "INSERT INTO subscriptions (uid, service_id, url, name, avatar_url, subscriber_count, " +
                        "description, notification_mode) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    it.uid,
                    it.serviceId,
                    it.url,
                    it.name,
                    it.avatarUrl,
                    it.subscriberCount,
                    it.description,
                    it.notificationMode,
                )
            }
            data.streams.forEach {
                connection.execute(
                    "INSERT INTO streams (uid, service_id, url, title, stream_type, duration, uploader, " +
                        "uploader_url, thumbnail_url, view_count, textual_upload_date, upload_date, " +
                        "is_upload_date_approximation) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    it.uid,
                    it.serviceId,
                    it.url,
                    it.title,
                    it.streamType,
                    it.durationSeconds,
                    it.uploader,
                    it.uploaderUrl,
                    it.thumbnailUrl,
                    it.viewCount,
                    it.textualUploadDate,
                    it.uploadDate,
                    it.isUploadDateApproximation,
                )
            }
            data.streamStates.forEach {
                connection.execute(
                    "INSERT INTO stream_state (stream_id, progress_time) VALUES (?, ?)",
                    it.streamId,
                    it.progressMillis,
                )
            }
            data.streamHistory.forEach {
                connection.execute(
                    "INSERT INTO stream_history (stream_id, access_date, repeat_count) VALUES (?, ?, ?)",
                    it.streamId,
                    it.accessDate,
                    it.repeatCount,
                )
            }
            data.playlists.forEach {
                connection.execute(
                    "INSERT INTO playlists (uid, name, is_thumbnail_permanent, thumbnail_stream_id, display_index) " +
                        "VALUES (?, ?, ?, ?, ?)",
                    it.uid,
                    it.name,
                    it.isThumbnailPermanent,
                    it.thumbnailStreamId,
                    it.displayIndex,
                )
            }
            data.playlistItems.forEach {
                connection.execute(
                    "INSERT INTO playlist_stream_join (playlist_id, stream_id, join_index) VALUES (?, ?, ?)",
                    it.playlistId,
                    it.streamId,
                    it.joinIndex,
                )
            }
            data.remotePlaylists.forEach {
                connection.execute(
                    "INSERT INTO remote_playlists (uid, service_id, name, url, thumbnail_url, uploader, " +
                        "display_index, stream_count) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    it.uid,
                    it.serviceId,
                    it.name,
                    it.url,
                    it.thumbnailUrl,
                    it.uploader,
                    it.displayIndex,
                    it.streamCount,
                )
            }
            data.feedGroups.forEach {
                connection.execute(
                    "INSERT INTO feed_group (uid, name, icon_id, sort_order) VALUES (?, ?, ?, ?)",
                    it.uid,
                    it.name,
                    it.iconId,
                    it.sortOrder,
                )
            }
            data.feedGroupMembers.forEach {
                connection.execute(
                    "INSERT INTO feed_group_subscription_join (group_id, subscription_id) VALUES (?, ?)",
                    it.groupId,
                    it.subscriptionId,
                )
            }
            data.searches.forEach {
                connection.execute(
                    "INSERT INTO search_history (id, service_id, search, creation_date) VALUES (?, ?, ?, ?)",
                    it.id,
                    it.serviceId,
                    it.search,
                    it.creationDate,
                )
            }
        }
        connection.execute("PRAGMA user_version = $NEWPIPE_LATEST_VERSION")
    }
}
