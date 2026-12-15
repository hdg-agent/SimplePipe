package com.hdg.simplepipe.core.extractor.internal

import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.ChannelItem
import com.hdg.simplepipe.core.extractor.model.Comment
import com.hdg.simplepipe.core.extractor.model.Description
import com.hdg.simplepipe.core.extractor.model.PageCursor
import com.hdg.simplepipe.core.extractor.model.PlaylistItem
import com.hdg.simplepipe.core.extractor.model.SearchResult
import com.hdg.simplepipe.core.extractor.model.UploadDate
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.localization.DateWrapper
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.ContentAvailability
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.Description as NewPipeDescription

/** Smallest image that is at least [minHeight] pixels high, else the largest one. */
internal fun List<Image>.preferredUrl(minHeight: Int): String? {
    val known = filter { it.height > 0 }
    val chosen =
        known.filter { it.height >= minHeight }.minByOrNull { it.height }
            ?: known.maxByOrNull { it.height }
            ?: firstOrNull()
    return chosen?.url
}

internal fun List<Image>.largestUrl(): String? =
    (
        filter {
            it.height > 0
        }.maxByOrNull { it.height } ?: firstOrNull()
    )?.url

/** NewPipe Extractor uses -1 for unknown counts. */
private fun Long.orNullIfUnknown(): Long? = takeIf { it >= 0 }

internal fun StreamType.toVideoType(): VideoType =
    when (this) {
        StreamType.LIVE_STREAM, StreamType.AUDIO_LIVE_STREAM -> VideoType.LIVE
        StreamType.POST_LIVE_STREAM -> VideoType.PAST_LIVE
        else -> VideoType.VIDEO
    }

internal fun ContentAvailability.toAvailability(): Availability =
    when (this) {
        ContentAvailability.MEMBERSHIP -> Availability.MEMBERS_ONLY
        ContentAvailability.PAID -> Availability.PAID
        ContentAvailability.UPCOMING -> Availability.UPCOMING
        ContentAvailability.AVAILABLE, ContentAvailability.UNKNOWN -> Availability.PUBLIC
    }

internal fun DateWrapper?.toUploadDate(text: String?): UploadDate? =
    this?.let { UploadDate(it.instant.toEpochMilli(), it.isApproximation, text?.takeIf(String::isNotBlank)) }

/**
 * The canonical `watch?v=` URL of a video, so that one video has one URL whether it comes from
 * a feed (`/shorts/`), a search or a channel tab. URLs are how the database identifies videos.
 */
internal fun canonicalVideoUrl(url: String): String =
    try {
        ServiceList.YouTube.streamLHFactory
            .fromUrl(url)
            .url
    } catch (_: ParsingException) {
        url
    }

private fun isShortUrl(url: String): Boolean = "/shorts/" in url

internal fun StreamInfoItem.toVideoItem(): VideoItem =
    VideoItem(
        url = canonicalVideoUrl(url),
        title = name,
        type = streamType.toVideoType(),
        durationSeconds = duration.takeIf { it > 0 },
        uploaderName = uploaderName?.takeIf(String::isNotBlank),
        uploaderUrl = uploaderUrl?.takeIf(String::isNotBlank),
        thumbnailUrl = thumbnails.preferredUrl(THUMBNAIL_MIN_HEIGHT),
        viewCount = viewCount.orNullIfUnknown(),
        uploadDate = uploadDate.toUploadDate(textualUploadDate),
        isShort = isShortFormContent || isShortUrl(url),
        availability = contentAvailability.toAvailability(),
    )

internal fun ChannelInfoItem.toChannelItem(): ChannelItem =
    ChannelItem(
        url = url,
        name = name,
        avatarUrl = thumbnails.preferredUrl(AVATAR_MIN_HEIGHT),
        description = description?.takeIf(String::isNotBlank),
        subscriberCount = subscriberCount.orNullIfUnknown(),
        videoCount = streamCount.orNullIfUnknown(),
        isVerified = isVerified,
    )

internal fun PlaylistInfoItem.toPlaylistItem(): PlaylistItem =
    PlaylistItem(
        url = url,
        name = name,
        thumbnailUrl = thumbnails.preferredUrl(THUMBNAIL_MIN_HEIGHT),
        uploaderName = uploaderName?.takeIf(String::isNotBlank),
        uploaderUrl = uploaderUrl?.takeIf(String::isNotBlank),
        videoCount = streamCount.orNullIfUnknown(),
    )

/** Search results SimplePipe can show; other item kinds are dropped. */
internal fun InfoItem.toSearchResult(): SearchResult? =
    when (this) {
        is StreamInfoItem -> SearchResult.Video(toVideoItem())
        is ChannelInfoItem -> SearchResult.Channel(toChannelItem())
        is PlaylistInfoItem -> SearchResult.Playlist(toPlaylistItem())
        else -> null
    }

internal fun NewPipeDescription.toDescription(): Description =
    Description(
        text = content(),
        format =
            when (type()) {
                NewPipeDescription.Type.HTML -> Description.Format.HTML
                NewPipeDescription.Type.MARKDOWN -> Description.Format.MARKDOWN
                NewPipeDescription.Type.PLAIN_TEXT -> Description.Format.PLAIN_TEXT
            },
    )

internal fun StreamInfo.toVideoDetails(): VideoDetails =
    VideoDetails(
        item =
            VideoItem(
                url = canonicalVideoUrl(url),
                title = name,
                type = streamType.toVideoType(),
                durationSeconds = duration.takeIf { it > 0 },
                uploaderName = uploaderName?.takeIf(String::isNotBlank),
                uploaderUrl = uploaderUrl?.takeIf(String::isNotBlank),
                thumbnailUrl = thumbnails.preferredUrl(THUMBNAIL_MIN_HEIGHT),
                viewCount = viewCount.orNullIfUnknown(),
                uploadDate = uploadDate.toUploadDate(textualUploadDate),
                isShort = isShortFormContent || isShortUrl(originalUrl.orEmpty()),
                availability = contentAvailability.toAvailability(),
            ),
        // The extractor leaves the description null when it cannot read it.
        description = description?.toDescription() ?: Description("", Description.Format.PLAIN_TEXT),
        likeCount = likeCount.orNullIfUnknown(),
        uploaderAvatarUrl = uploaderAvatars.preferredUrl(AVATAR_MIN_HEIGHT),
        uploaderSubscriberCount = uploaderSubscriberCount.orNullIfUnknown(),
        isUploaderVerified = isUploaderVerified,
        ageLimit = ageLimit,
        category = category?.takeIf(String::isNotBlank),
        tags = tags.orEmpty(),
        relatedVideos = relatedItems.orEmpty().filterIsInstance<StreamInfoItem>().map { it.toVideoItem() },
        playback = toPlayback(),
    )

internal fun CommentsInfoItem.toComment(replies: PageCursor<Comment>?): Comment =
    Comment(
        id = commentId,
        text = commentText.toDescription(),
        authorName = uploaderName.orEmpty(),
        authorUrl = uploaderUrl?.takeIf(String::isNotBlank),
        authorAvatarUrl = uploaderAvatars.preferredUrl(COMMENT_AVATAR_MIN_HEIGHT),
        isAuthorVerified = isUploaderVerified,
        isByUploader = isChannelOwner,
        likeCount = likeCount.toLong().orNullIfUnknown(),
        uploadDate = uploadDate.toUploadDate(textualUploadDate),
        isPinned = isPinned,
        isHeartedByUploader = isHeartedByUploader,
        isEdited = isEdited,
        replyCount = replyCount.toLong().takeIf { it > 0 },
        replies = replies,
    )

/** Thumbnails are shown at most about 360 px high in lists. */
private const val THUMBNAIL_MIN_HEIGHT = 360
private const val AVATAR_MIN_HEIGHT = 176
private const val COMMENT_AVATAR_MIN_HEIGHT = 88
