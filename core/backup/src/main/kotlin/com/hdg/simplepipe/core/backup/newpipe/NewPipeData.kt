package com.hdg.simplepipe.core.backup.newpipe

/** NewPipe's service id for YouTube, the only service SimplePipe supports. */
internal const val YOUTUBE_SERVICE_ID = 0

/** Content of a NewPipe database (schema version 9), table by table. Ids are NewPipe's. */
internal data class NewPipeData(
    val subscriptions: List<Subscription> = emptyList(),
    val streams: List<Stream> = emptyList(),
    val streamStates: List<StreamState> = emptyList(),
    val streamHistory: List<StreamHistory> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val playlistItems: List<PlaylistItem> = emptyList(),
    val remotePlaylists: List<RemotePlaylist> = emptyList(),
    val feedGroups: List<FeedGroup> = emptyList(),
    val feedGroupMembers: List<FeedGroupMember> = emptyList(),
    val searches: List<Search> = emptyList(),
) {
    data class Subscription(
        val uid: Long,
        val serviceId: Int,
        val url: String?,
        val name: String?,
        val avatarUrl: String?,
        val subscriberCount: Long?,
        val description: String?,
        val notificationMode: Int,
    )

    data class Stream(
        val uid: Long,
        val serviceId: Int,
        val url: String,
        val title: String,
        val streamType: String,
        val durationSeconds: Long,
        val uploader: String,
        val uploaderUrl: String?,
        val thumbnailUrl: String?,
        val viewCount: Long?,
        val textualUploadDate: String?,
        val uploadDate: Long?,
        val isUploadDateApproximation: Boolean?,
    )

    data class StreamState(
        val streamId: Long,
        val progressMillis: Long,
    )

    data class StreamHistory(
        val streamId: Long,
        val accessDate: Long,
        val repeatCount: Long,
    )

    data class Playlist(
        val uid: Long,
        val name: String?,
        val isThumbnailPermanent: Boolean,
        /** NewPipe uses -1 for "no thumbnail stream". */
        val thumbnailStreamId: Long,
        val displayIndex: Long,
    )

    data class PlaylistItem(
        val playlistId: Long,
        val streamId: Long,
        val joinIndex: Int,
    )

    data class RemotePlaylist(
        val uid: Long,
        val serviceId: Int,
        val name: String?,
        val url: String?,
        val thumbnailUrl: String?,
        val uploader: String?,
        val displayIndex: Long,
        val streamCount: Long?,
    )

    data class FeedGroup(
        val uid: Long,
        val name: String,
        val iconId: Int,
        val sortOrder: Long,
    )

    data class FeedGroupMember(
        val groupId: Long,
        val subscriptionId: Long,
    )

    data class Search(
        val id: Long,
        val serviceId: Int,
        val search: String?,
        val creationDate: Long?,
    )
}

/**
 * NewPipe's rule for a finished video: less than 60 s left and at least 3/4 watched
 * (`StreamStateEntity.isFinished`). SimplePipe imports finished videos as watched.
 */
internal fun isFinishedInNewPipe(
    progressMillis: Long,
    durationSeconds: Long,
): Boolean {
    val durationMillis = durationSeconds * 1000
    return durationSeconds > 0 &&
        progressMillis >= durationMillis - NEWPIPE_FINISHED_END_MILLIS &&
        progressMillis >= durationMillis * 3 / 4
}

private const val NEWPIPE_FINISHED_END_MILLIS = 60_000L
