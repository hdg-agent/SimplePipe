package com.hdg.simplepipe.core.backup.newpipe

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import com.hdg.simplepipe.core.backup.BackupException
import com.hdg.simplepipe.core.backup.sql.execute
import com.hdg.simplepipe.core.backup.sql.longOrNull
import com.hdg.simplepipe.core.backup.sql.query
import com.hdg.simplepipe.core.backup.sql.textOrNull
import com.hdg.simplepipe.core.backup.sql.transaction
import com.hdg.simplepipe.core.backup.sql.userVersion

/** Reads a NewPipe database, after bringing it to [NEWPIPE_LATEST_VERSION]. */
internal object NewPipeDatabaseReader {
    /**
     * Upgrades the database behind [connection] to [NEWPIPE_LATEST_VERSION] with NewPipe's own
     * migrations. It modifies the database: call it on a copy of the backup only.
     */
    fun upgrade(connection: SQLiteConnection) {
        val version =
            try {
                connection.userVersion()
            } catch (exception: SQLiteException) {
                throw BackupException.NotANewPipeBackup("Not an SQLite database", exception)
            }
        when {
            version < 1 -> throw BackupException.NotANewPipeBackup("Database has no version")
            version > NEWPIPE_LATEST_VERSION -> throw BackupException.UnsupportedNewPipeVersion(version)
        }
        if (version == NEWPIPE_LATEST_VERSION) return

        connection.transaction {
            for (from in version until NEWPIPE_LATEST_VERSION) {
                NEWPIPE_MIGRATIONS.getValue(from).forEach { connection.execute(it) }
            }
            connection.execute("PRAGMA user_version = $NEWPIPE_LATEST_VERSION")
        }
    }

    /** Reads every table SimplePipe uses. Expects a database at [NEWPIPE_LATEST_VERSION]. */
    fun read(connection: SQLiteConnection): NewPipeData {
        check(connection.userVersion() == NEWPIPE_LATEST_VERSION) { "Upgrade the database before reading it" }
        return NewPipeData(
            subscriptions =
                connection.query(
                    "SELECT uid, service_id, url, name, avatar_url, subscriber_count, description, notification_mode " +
                        "FROM subscriptions",
                ) {
                    NewPipeData.Subscription(
                        uid = it.getLong(0),
                        serviceId = it.getLong(1).toInt(),
                        url = it.textOrNull(2),
                        name = it.textOrNull(3),
                        avatarUrl = it.textOrNull(4),
                        subscriberCount = it.longOrNull(5),
                        description = it.textOrNull(6),
                        notificationMode = it.getLong(7).toInt(),
                    )
                },
            streams =
                connection.query(
                    "SELECT uid, service_id, url, title, stream_type, duration, uploader, uploader_url, " +
                        "thumbnail_url, view_count, textual_upload_date, upload_date, is_upload_date_approximation " +
                        "FROM streams",
                ) {
                    NewPipeData.Stream(
                        uid = it.getLong(0),
                        serviceId = it.getLong(1).toInt(),
                        url = it.getText(2),
                        title = it.getText(3),
                        streamType = it.getText(4),
                        durationSeconds = it.getLong(5),
                        uploader = it.getText(6),
                        uploaderUrl = it.textOrNull(7),
                        thumbnailUrl = it.textOrNull(8),
                        viewCount = it.longOrNull(9),
                        textualUploadDate = it.textOrNull(10),
                        uploadDate = it.longOrNull(11),
                        isUploadDateApproximation = it.longOrNull(12)?.let { flag -> flag != 0L },
                    )
                },
            streamStates =
                connection.query("SELECT stream_id, progress_time FROM stream_state") {
                    NewPipeData.StreamState(streamId = it.getLong(0), progressMillis = it.getLong(1))
                },
            streamHistory =
                connection.query("SELECT stream_id, access_date, repeat_count FROM stream_history") {
                    NewPipeData.StreamHistory(
                        streamId = it.getLong(0),
                        accessDate = it.getLong(1),
                        repeatCount = it.getLong(2),
                    )
                },
            playlists =
                connection.query(
                    "SELECT uid, name, is_thumbnail_permanent, thumbnail_stream_id, display_index FROM playlists",
                ) {
                    NewPipeData.Playlist(
                        uid = it.getLong(0),
                        name = it.textOrNull(1),
                        isThumbnailPermanent = it.getLong(2) != 0L,
                        thumbnailStreamId = it.getLong(3),
                        displayIndex = it.getLong(4),
                    )
                },
            playlistItems =
                connection.query(
                    "SELECT playlist_id, stream_id, join_index FROM playlist_stream_join",
                ) {
                    NewPipeData.PlaylistItem(
                        playlistId = it.getLong(0),
                        streamId = it.getLong(1),
                        joinIndex = it.getLong(2).toInt(),
                    )
                },
            remotePlaylists =
                connection.query(
                    "SELECT uid, service_id, name, url, thumbnail_url, uploader, display_index, stream_count " +
                        "FROM remote_playlists",
                ) {
                    NewPipeData.RemotePlaylist(
                        uid = it.getLong(0),
                        serviceId = it.getLong(1).toInt(),
                        name = it.textOrNull(2),
                        url = it.textOrNull(3),
                        thumbnailUrl = it.textOrNull(4),
                        uploader = it.textOrNull(5),
                        displayIndex = it.getLong(6),
                        streamCount = it.longOrNull(7),
                    )
                },
            feedGroups =
                connection.query("SELECT uid, name, icon_id, sort_order FROM feed_group") {
                    NewPipeData.FeedGroup(
                        uid = it.getLong(0),
                        name = it.getText(1),
                        iconId = it.getLong(2).toInt(),
                        sortOrder = it.getLong(3),
                    )
                },
            feedGroupMembers =
                connection.query(
                    "SELECT group_id, subscription_id FROM feed_group_subscription_join",
                ) {
                    NewPipeData.FeedGroupMember(groupId = it.getLong(0), subscriptionId = it.getLong(1))
                },
            searches =
                connection.query(
                    "SELECT id, service_id, search, creation_date FROM search_history",
                ) {
                    NewPipeData.Search(
                        id = it.getLong(0),
                        serviceId = it.getLong(1).toInt(),
                        search = it.textOrNull(2),
                        creationDate = it.longOrNull(3),
                    )
                },
        )
    }
}
