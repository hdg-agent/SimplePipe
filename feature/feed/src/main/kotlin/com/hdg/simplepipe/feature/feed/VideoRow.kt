package com.hdg.simplepipe.feature.feed

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.data.model.FeedEntry
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme

/** A feed video: thumbnail with duration and progress, title, channel and metadata. */
@Composable
internal fun VideoRow(
    entry: FeedEntry,
    onWatchedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Thumbnail(
            entry = entry,
            modifier =
                Modifier
                    .width(160.dp)
                    .alpha(if (entry.watched) WATCHED_ALPHA else 1f),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.uploaderName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = metadata(entry),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        IconToggleButton(checked = entry.watched, onCheckedChange = onWatchedChange) {
            Icon(
                painter = painterResource(if (entry.watched) R.drawable.ic_check_circle else R.drawable.ic_circle),
                contentDescription =
                    stringResource(if (entry.watched) R.string.feed_mark_unwatched else R.string.feed_mark_watched),
            )
        }
    }
}

@Composable
private fun Thumbnail(
    entry: FeedEntry,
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
            model = entry.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        val duration = entry.durationSeconds
        val badge =
            when {
                entry.isLive -> stringResource(R.string.feed_badge_live)
                duration != null -> formatDuration(duration)
                entry.isShort -> stringResource(R.string.feed_badge_short)
                else -> null
            }
        if (badge != null) {
            Surface(
                color = MaterialTheme.colorScheme.scrim.copy(alpha = BADGE_ALPHA),
                contentColor = MaterialTheme.colorScheme.surface,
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
        val duration = entry.durationSeconds
        if (!entry.watched && duration != null && entry.positionMs > 0) {
            LinearProgressIndicator(
                progress = { (entry.positionMs / (duration * MILLIS_PER_SECOND.toFloat())).coerceIn(0f, 1f) },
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
private fun metadata(entry: FeedEntry): String {
    val parts =
        buildList {
            entry.viewCount?.let {
                add(
                    pluralStringResource(
                        R.plurals.feed_views,
                        it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        formatCount(it),
                    ),
                )
            }
            entry.uploadDate?.let { add(formatRelativeDate(it)) }
            if (entry.isMembersOnly) add(stringResource(R.string.feed_members_only))
        }
    return parts.joinToString(" · ")
}

private const val WATCHED_ALPHA = 0.5f
private const val BADGE_ALPHA = 0.75f
private const val MILLIS_PER_SECOND = 1000L

@Preview(showBackground = true)
@Composable
private fun VideoRowPreview() {
    SimplePipeTheme(dynamicColor = false) {
        VideoRow(entry = previewEntry(), onWatchedChange = {})
    }
}

internal fun previewEntry(
    id: Long = 1,
    watched: Boolean = false,
) = FeedEntry(
    videoId = id,
    url = "https://www.youtube.com/watch?v=preview$id",
    title = "A video title that is long enough to wrap on two lines in the feed",
    durationSeconds = 754,
    uploaderName = "Channel name",
    uploaderUrl = null,
    thumbnailUrl = null,
    viewCount = 123_456,
    uploadDate = System.currentTimeMillis() - 3 * 60 * 60 * 1000,
    isUploadDateApproximation = false,
    isShort = false,
    isLive = false,
    isMembersOnly = false,
    watched = watched,
    positionMs = 300_000,
)
