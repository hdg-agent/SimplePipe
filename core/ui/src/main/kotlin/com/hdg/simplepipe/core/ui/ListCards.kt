package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.extractor.model.ChannelItem

/** A channel in a list: avatar, name and subscriber count. */
@Composable
fun ChannelCard(
    channel: ChannelItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subscriberCount = channel.subscriberCount
    ListItem(
        modifier = modifier.clickable(onClick = onClick),
        leadingContent = {
            AsyncImage(
                model = channel.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
        headlineContent = { Text(channel.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent =
            if (subscriberCount != null) {
                { Text(subscribersText(subscriberCount)) }
            } else {
                null
            },
    )
}

/** A playlist in a list: thumbnail, name, owner and number of videos. */
@Composable
fun PlaylistCard(
    name: String,
    thumbnailUrl: String?,
    uploaderName: String?,
    videoCount: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    ListItem(
        modifier = modifier.clickable(onClick = onClick),
        leadingContent = {
            Box(
                modifier =
                    Modifier
                        .width(112.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        },
        headlineContent = { Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val count = videoCount?.let { pluralStringResource(R.plurals.ui_videos, it.toQuantity(), formatCount(it)) }
            Text(listOfNotNull(uploaderName, count).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = trailing,
    )
}

/** "1.2M subscribers", in the user's language. */
@Composable
fun subscribersText(count: Long): String =
    pluralStringResource(R.plurals.ui_subscribers, count.toQuantity(), formatCount(count))

private fun Long.toQuantity(): Int = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
