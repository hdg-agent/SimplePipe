package com.hdg.simplepipe.core.data

import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.UploadDate
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType

/** Builds the stored video, attributing it to [subscription] when YouTube gave no uploader. */
internal fun VideoItem.toEntity(subscription: SubscriptionEntity): VideoEntity =
    toEntity(fallbackUploaderName = subscription.name, fallbackUploaderUrl = subscription.url)

/** Builds the stored video; the fallbacks stand in for an uploader YouTube did not give. */
internal fun VideoItem.toEntity(
    fallbackUploaderName: String = "",
    fallbackUploaderUrl: String? = null,
): VideoEntity =
    VideoEntity(
        url = url,
        title = title,
        streamType = type.newPipeName,
        durationSeconds = durationSeconds ?: 0,
        uploaderName = uploaderName ?: fallbackUploaderName,
        uploaderUrl = uploaderUrl ?: fallbackUploaderUrl,
        thumbnailUrl = thumbnailUrl,
        viewCount = viewCount,
        uploadDate = uploadDate?.epochMillis,
        isUploadDateApproximation = uploadDate?.isApproximation,
        textualUploadDate = uploadDate?.text,
        isShort = isShort,
        availability =
            when (availability) {
                Availability.PUBLIC -> VideoEntity.AVAILABILITY_PUBLIC
                Availability.MEMBERS_ONLY -> VideoEntity.AVAILABILITY_MEMBERS_ONLY
                Availability.PAID -> VideoEntity.AVAILABILITY_PAID
                Availability.UPCOMING -> VideoEntity.AVAILABILITY_UPCOMING
            },
    )

/**
 * Keeps what [existing] knows better: RSS feeds have no duration and the Videos tab only gives
 * approximate dates ("3 weeks ago"), so a known duration and an exact date are never replaced.
 */
internal fun VideoEntity.mergedWith(existing: VideoEntity?): VideoEntity {
    if (existing == null) return this
    val keepExistingDate =
        existing.uploadDate != null && existing.isUploadDateApproximation == false && isUploadDateApproximation != false
    return copy(
        id = existing.id,
        durationSeconds = if (durationSeconds > 0) durationSeconds else existing.durationSeconds,
        uploaderName = uploaderName.ifBlank { existing.uploaderName },
        uploaderUrl = uploaderUrl ?: existing.uploaderUrl,
        thumbnailUrl = thumbnailUrl ?: existing.thumbnailUrl,
        viewCount = viewCount ?: existing.viewCount,
        uploadDate = if (keepExistingDate) existing.uploadDate else uploadDate ?: existing.uploadDate,
        isUploadDateApproximation =
            if (keepExistingDate) {
                existing.isUploadDateApproximation
            } else {
                isUploadDateApproximation
                    ?: existing.isUploadDateApproximation
            },
        textualUploadDate = textualUploadDate ?: existing.textualUploadDate,
        isShort = isShort || existing.isShort,
    )
}

internal fun VideoEntity.toEntry(
    watched: Boolean,
    positionMs: Long,
): VideoEntry =
    VideoEntry(
        videoId = id,
        url = url,
        title = title,
        durationSeconds = durationSeconds.takeIf { it > 0 },
        uploaderName = uploaderName,
        uploaderUrl = uploaderUrl,
        thumbnailUrl = thumbnailUrl,
        viewCount = viewCount,
        uploadDate = uploadDate,
        isUploadDateApproximation = isUploadDateApproximation ?: false,
        isShort = isShort,
        isLive = streamType == VideoType.LIVE.newPipeName,
        isMembersOnly = availability == VideoEntity.AVAILABILITY_MEMBERS_ONLY,
        watched = watched,
        positionMs = positionMs,
    )

/**
 * Stores [item], merged with what is already known about it, and returns its id. Call inside a
 * write transaction when several videos are stored together.
 */
internal suspend fun SimplePipeDatabase.storeVideo(item: VideoItem): Long {
    val dao = videoDao()
    return dao.upsertByUrl(item.toEntity().mergedWith(dao.getByUrl(item.url)))
}

/** The stored video as YouTube described it, to add it to a playlist or play it. */
fun VideoEntry.toVideoItem(): VideoItem =
    VideoItem(
        url = url,
        title = title,
        type = if (isLive) VideoType.LIVE else VideoType.VIDEO,
        durationSeconds = durationSeconds,
        uploaderName = uploaderName.ifBlank { null },
        uploaderUrl = uploaderUrl,
        thumbnailUrl = thumbnailUrl,
        viewCount = viewCount,
        uploadDate = uploadDate?.let { UploadDate(it, isUploadDateApproximation, null) },
        isShort = isShort,
        availability = if (isMembersOnly) Availability.MEMBERS_ONLY else Availability.PUBLIC,
    )
