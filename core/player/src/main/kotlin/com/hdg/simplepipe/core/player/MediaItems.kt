package com.hdg.simplepipe.core.player

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.UploadDate
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType

/**
 * A queue entry for [video]. The media id is the video URL: the player extracts the streams
 * only when the entry is about to play, because stream URLs expire.
 *
 * [startPositionMs] is a start the user asked for (a link with a time): the saved position
 * does not override it.
 */
fun VideoItem.toMediaItem(startPositionMs: Long? = null): MediaItem =
    MediaItem
        .Builder()
        .setMediaId(url)
        .setMediaMetadata(
            MediaMetadata
                .Builder()
                .setTitle(title)
                .setArtist(uploaderName)
                .setArtworkUri(thumbnailUrl?.toUri())
                .setDurationMs(durationSeconds?.times(MILLIS_PER_SECOND))
                .setMediaType(MediaMetadata.MEDIA_TYPE_VIDEO)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setExtras(
                    Bundle().apply {
                        putString(EXTRA_UPLOADER_URL, uploaderUrl)
                        putString(EXTRA_TYPE, type.name)
                        putBoolean(EXTRA_IS_SHORT, isShort)
                        uploadDate?.let {
                            putLong(EXTRA_UPLOAD_DATE, it.epochMillis)
                            putBoolean(EXTRA_UPLOAD_DATE_APPROXIMATE, it.isApproximation)
                        }
                        viewCount?.let { putLong(EXTRA_VIEW_COUNT, it) }
                        startPositionMs?.let { putLong(EXTRA_START_POSITION, it) }
                    },
                ).build(),
        ).build()

/** The video of a queue entry made by [toMediaItem]. */
fun MediaItem.toVideoItem(): VideoItem {
    val metadata = mediaMetadata
    val extras = metadata.extras ?: Bundle.EMPTY
    return VideoItem(
        url = mediaId,
        title = metadata.title?.toString().orEmpty(),
        type =
            extras.getString(EXTRA_TYPE)?.let { name -> VideoType.entries.firstOrNull { it.name == name } }
                ?: VideoType.VIDEO,
        durationSeconds = metadata.durationMs?.div(MILLIS_PER_SECOND),
        uploaderName = metadata.artist?.toString(),
        uploaderUrl = extras.getString(EXTRA_UPLOADER_URL),
        thumbnailUrl = metadata.artworkUri?.toString(),
        viewCount = extras.longOrNull(EXTRA_VIEW_COUNT),
        uploadDate =
            extras.longOrNull(EXTRA_UPLOAD_DATE)?.let {
                UploadDate(it, isApproximation = extras.getBoolean(EXTRA_UPLOAD_DATE_APPROXIMATE, true), text = null)
            },
        isShort = extras.getBoolean(EXTRA_IS_SHORT),
        availability = Availability.PUBLIC,
    )
}

/** The start the user asked for with [toMediaItem], if any. */
internal val MediaItem.requestedStartMs: Long?
    get() = mediaMetadata.extras?.longOrNull(EXTRA_START_POSITION)

private fun Bundle.longOrNull(key: String): Long? = if (containsKey(key)) getLong(key) else null

private const val MILLIS_PER_SECOND = 1000L
private const val EXTRA_UPLOADER_URL = "com.hdg.simplepipe.UPLOADER_URL"
private const val EXTRA_TYPE = "com.hdg.simplepipe.TYPE"
private const val EXTRA_IS_SHORT = "com.hdg.simplepipe.IS_SHORT"
private const val EXTRA_UPLOAD_DATE = "com.hdg.simplepipe.UPLOAD_DATE"
private const val EXTRA_UPLOAD_DATE_APPROXIMATE = "com.hdg.simplepipe.UPLOAD_DATE_APPROXIMATE"
private const val EXTRA_VIEW_COUNT = "com.hdg.simplepipe.VIEW_COUNT"
private const val EXTRA_START_POSITION = "com.hdg.simplepipe.START_POSITION"
