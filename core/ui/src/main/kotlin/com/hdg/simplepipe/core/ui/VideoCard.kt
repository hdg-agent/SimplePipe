package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.data.model.VideoState
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType

/** What a video row shows, whether the video comes from the database or from YouTube. */
@Immutable
data class VideoCardData(
    val url: String,
    val title: String,
    val uploaderName: String?,
    val thumbnailUrl: String?,
    /** Null when unknown or live. */
    val durationSeconds: Long?,
    val viewCount: Long?,
    /** Epoch milliseconds. */
    val uploadDate: Long?,
    val isLive: Boolean,
    val isShort: Boolean,
    val isMembersOnly: Boolean,
    val watched: Boolean = false,
    val positionMs: Long = 0,
)

fun VideoEntry.toCardData() =
    VideoCardData(
        url = url,
        title = title,
        uploaderName = uploaderName.ifBlank { null },
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        viewCount = viewCount,
        uploadDate = uploadDate,
        isLive = isLive,
        isShort = isShort,
        isMembersOnly = isMembersOnly,
        watched = watched,
        positionMs = positionMs,
    )

/** [state] is the user's state for the video, when it was watched or started. */
fun VideoItem.toCardData(state: VideoState? = null) =
    VideoCardData(
        url = url,
        title = title,
        uploaderName = uploaderName,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds?.takeIf { it > 0 },
        viewCount = viewCount,
        uploadDate = uploadDate?.epochMillis,
        isLive = type == VideoType.LIVE,
        isShort = isShort,
        isMembersOnly = availability == Availability.MEMBERS_ONLY,
        watched = state?.watched == true,
        positionMs = state?.positionMs ?: 0,
    )

/**
 * A video: thumbnail with duration and progress, title, channel and metadata. [trailing] holds
 * the row's actions, such as the watched toggle or a menu.
 */
@Composable
fun VideoCard(
    video: VideoCardData,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    // The watched state and progress are only visual (faded thumbnail, bar): say them too.
    val state = watchState(video)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(onClickLabel = stringResource(R.string.ui_play), onClick = onClick)
                    } else {
                        Modifier
                    },
                ).semantics { if (state != null) stateDescription = state }
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Thumbnail(
            video = video,
            modifier =
                Modifier
                    .width(160.dp)
                    .alpha(if (video.watched) WATCHED_ALPHA else 1f),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            video.uploaderName?.let { uploader ->
                Text(
                    text = uploader,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = metadata(video),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        trailing()
    }
}

/** Toggles a video between watched and unwatched. */
@Composable
fun WatchedToggle(
    watched: Boolean,
    onWatchedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    IconToggleButton(checked = watched, onCheckedChange = onWatchedChange, modifier = modifier) {
        Icon(
            painter = painterResource(if (watched) R.drawable.ic_check_circle else R.drawable.ic_circle),
            contentDescription = stringResource(if (watched) R.string.ui_mark_unwatched else R.string.ui_mark_watched),
        )
    }
}

@Composable
private fun Thumbnail(
    video: VideoCardData,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        val durationSeconds = video.durationSeconds
        val badge =
            when {
                video.isLive -> stringResource(R.string.ui_badge_live)
                durationSeconds != null -> formatDuration(durationSeconds)
                video.isShort -> stringResource(R.string.ui_badge_short)
                else -> null
            }
        if (badge != null) {
            Surface(
                // Always light on a dark badge: the thumbnail behind it has no theme.
                color = Color.Black.copy(alpha = BADGE_ALPHA),
                contentColor = Color.White,
                shape = RoundedCornerShape(4.dp),
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp),
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        if (!video.watched && durationSeconds != null && video.positionMs > 0) {
            LinearProgressIndicator(
                progress = { (video.positionMs / (durationSeconds * MILLIS_PER_SECOND.toFloat())).coerceIn(0f, 1f) },
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                drawStopIndicator = {},
                gapSize = 0.dp,
            )
        }
    }
}

@Composable
private fun watchState(video: VideoCardData): String? {
    val durationSeconds = video.durationSeconds
    return when {
        video.watched -> {
            stringResource(R.string.ui_state_watched)
        }

        durationSeconds != null && durationSeconds > 0 && video.positionMs > 0 -> {
            val percent = (video.positionMs * PERCENT / (durationSeconds * MILLIS_PER_SECOND)).coerceIn(1L, PERCENT)
            stringResource(R.string.ui_state_progress, percent.toInt())
        }

        else -> {
            null
        }
    }
}

@Composable
private fun metadata(video: VideoCardData): String {
    val parts =
        buildList {
            video.viewCount?.let {
                add(
                    pluralStringResource(
                        R.plurals.ui_views,
                        it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        formatCount(it),
                    ),
                )
            }
            video.uploadDate?.let { add(formatRelativeDate(it)) }
            if (video.isMembersOnly) add(stringResource(R.string.ui_members_only))
        }
    return parts.joinToString(" · ")
}

private const val WATCHED_ALPHA = 0.5f
private const val BADGE_ALPHA = 0.75f
private const val MILLIS_PER_SECOND = 1000L
private const val PERCENT = 100L

@Preview(showBackground = true)
@Composable
private fun VideoCardPreview() {
    SimplePipeTheme(dynamicColor = false) {
        VideoCard(video = previewVideo(), trailing = { WatchedToggle(watched = false, onWatchedChange = {}) })
    }
}

/** Sample data for previews. */
fun previewVideo(
    id: Long = 1,
    watched: Boolean = false,
) = VideoCardData(
    url = "https://www.youtube.com/watch?v=preview$id",
    title = "A video title that is long enough to wrap on two lines in the list",
    uploaderName = "Channel name",
    thumbnailUrl = null,
    durationSeconds = 754,
    viewCount = 123_456,
    uploadDate = System.currentTimeMillis() - 3 * 60 * 60 * 1000,
    isLive = false,
    isShort = false,
    isMembersOnly = false,
    watched = watched,
    positionMs = 300_000,
)
