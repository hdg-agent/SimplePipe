package com.hdg.simplepipe.feature.player

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.extractor.model.Comment
import com.hdg.simplepipe.core.extractor.model.CommentSort
import com.hdg.simplepipe.core.extractor.model.Description
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.ui.AddToPlaylistDialog
import com.hdg.simplepipe.core.ui.ExternalLinks
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.MessageBlock
import com.hdg.simplepipe.core.ui.RemoteList
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.VideoMenuButton
import com.hdg.simplepipe.core.ui.formatCount
import com.hdg.simplepipe.core.ui.formatRelativeDate
import com.hdg.simplepipe.core.ui.loadMoreFooter
import com.hdg.simplepipe.core.ui.messageRes
import com.hdg.simplepipe.core.ui.rememberDownloadAction
import com.hdg.simplepipe.core.ui.toCardData
import com.hdg.simplepipe.core.ui.R as UiR

/** The tabs under the video description. */
internal enum class DetailsTab {
    QUEUE,
    RELATED,
    COMMENTS,
}

/** What the details panel does when the user acts on it. */
internal class DetailsActions(
    val onRetryDetails: () -> Unit,
    val onOpenComments: () -> Unit,
    val onCommentSort: (CommentSort) -> Unit,
    val onLoadMoreComments: () -> Unit,
    val onToggleReplies: (Comment) -> Unit,
    val onLoadMoreReplies: (String) -> Unit,
    val onPlayRelated: (VideoItem) -> Unit,
    val onOpenChannel: (String) -> Unit,
    /**
     * Opens a link of a description or a comment: a timestamp seeks, a YouTube link opens in
     * SimplePipe, anything else in the browser.
     */
    val onLink: (String) -> Unit,
)

/**
 * The header of the panel: title, counts, uploader and description. [title] and [uploader]
 * come from the queue, so they show before the details load.
 */
@Composable
internal fun DetailsHeader(
    title: String,
    uploader: String?,
    uploaderUrl: String?,
    video: VideoItem?,
    details: Loadable<VideoDetails>,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    val loaded = (details as? Loadable.Loaded)?.value
    Column(modifier = modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = if (expanded) Int.MAX_VALUE else TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        loaded?.let { CountsLine(it) }
        UploaderRow(
            name = uploader ?: loaded?.item?.uploaderName,
            avatarUrl = loaded?.uploaderAvatarUrl,
            subscriberCount = loaded?.uploaderSubscriberCount,
            isVerified = loaded?.isUploaderVerified == true,
            onClick = (uploaderUrl ?: loaded?.item?.uploaderUrl)?.let { url -> { actions.onOpenChannel(url) } },
        )
        video?.let { VideoActions(it) }
        when (details) {
            Loadable.Loading -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            is Loadable.Failed -> {
                MessageBlock(stringResource(details.error.messageRes()), onRetry = actions.onRetryDetails)
            }

            is Loadable.Loaded -> {
                val description = details.value.description
                if (description.text.isNotBlank()) {
                    RichText(
                        text = description,
                        onLink = actions.onLink,
                        maxLines = if (expanded) Int.MAX_VALUE else DESCRIPTION_LINES,
                    )
                    TextButton(onClick = { expanded = !expanded }, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(if (expanded) R.string.player_show_less else R.string.player_show_more))
                    }
                }
            }
        }
    }
}

/** Share the video, open it in the browser, add it to a playlist, download it. */
@Composable
private fun VideoActions(video: VideoItem) {
    val context = LocalContext.current
    var addingToPlaylist by rememberSaveable(video.url) { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActionChip(UiR.drawable.ic_share, stringResource(UiR.string.ui_share)) {
            ExternalLinks.share(context, video.url, video.title)
        }
        ActionChip(UiR.drawable.ic_open_in_browser, stringResource(R.string.player_browser)) {
            ExternalLinks.openInBrowser(context, video.url)
        }
        ActionChip(UiR.drawable.ic_playlist_add, stringResource(R.string.player_save)) { addingToPlaylist = true }
        rememberDownloadAction(video)?.let { action ->
            ActionChip(
                icon = if (action.onClick != null) UiR.drawable.ic_download else UiR.drawable.ic_check_circle,
                label = stringResource(action.label),
                enabled = action.onClick != null,
                onClick = { action.onClick?.invoke() },
            )
        }
    }
    if (addingToPlaylist) {
        AddToPlaylistDialog(video = video, onDismiss = { addingToPlaylist = false })
    }
}

@Composable
private fun ActionChip(
    icon: Int,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
    )
}

@Composable
private fun CountsLine(details: VideoDetails) {
    val parts =
        buildList {
            details.item.viewCount?.let {
                add(pluralStringResource(UiR.plurals.ui_views, it.toQuantity(), formatCount(it)))
            }
            details.item.uploadDate?.let { add(formatRelativeDate(it.epochMillis)) }
        }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        details.likeCount?.let { LikeCount(it) }
    }
}

@Composable
private fun LikeCount(count: Long) {
    val description = pluralStringResource(R.plurals.player_likes, count.toQuantity(), formatCount(count))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Icon(painterResource(R.drawable.ic_thumb_up), contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
            text = formatCount(count),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun UploaderRow(
    name: String?,
    avatarUrl: String?,
    subscriberCount: Long?,
    isVerified: Boolean,
    onClick: (() -> Unit)?,
) {
    name ?: return
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(
                    enabled = onClick != null,
                    onClickLabel = stringResource(UiR.string.ui_open_channel),
                    role = Role.Button,
                ) { onClick?.invoke() }
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(avatarUrl, size = 40)
        Column(Modifier.weight(1f)) {
            AuthorName(name, isVerified, MaterialTheme.typography.titleSmall)
            subscriberCount?.let {
                Text(
                    text = pluralStringResource(UiR.plurals.ui_subscribers, it.toQuantity(), formatCount(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Avatar(
    url: String?,
    size: Int,
) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun AuthorName(
    name: String,
    isVerified: Boolean,
    style: TextStyle,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = name,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (isVerified) {
            Icon(
                painter = painterResource(R.drawable.ic_verified),
                contentDescription = stringResource(R.string.player_verified),
                modifier = Modifier.padding(start = 4.dp).size(14.dp),
            )
        }
    }
}

/** The tabs, with the number of comments once known. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailsTabs(
    tabs: List<DetailsTab>,
    selected: DetailsTab,
    commentCount: Long?,
    onSelect: (DetailsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrimaryTabRow(selectedTabIndex = tabs.indexOf(selected).coerceAtLeast(0), modifier = modifier) {
        tabs.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    Text(
                        when (tab) {
                            DetailsTab.QUEUE -> {
                                stringResource(R.string.player_queue)
                            }

                            DetailsTab.RELATED -> {
                                stringResource(R.string.player_related)
                            }

                            DetailsTab.COMMENTS -> {
                                commentCount?.let { stringResource(R.string.player_comments_count, formatCount(it)) }
                                    ?: stringResource(R.string.player_comments)
                            }
                        },
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

/** Related videos: tapping one plays it. */
internal fun LazyListScope.relatedVideos(
    details: Loadable<VideoDetails>,
    actions: DetailsActions,
) {
    val related = (details as? Loadable.Loaded)?.value?.relatedVideos ?: return
    if (related.isEmpty()) {
        item(key = "related-empty") { MessageBlock(stringResource(R.string.player_related_empty)) }
        return
    }
    items(related, key = { "related:${it.url}" }) { video ->
        VideoCard(
            video = video.toCardData(),
            onClick = { actions.onPlayRelated(video) },
            trailing = { VideoMenuButton(video = video, onOpenChannel = actions.onOpenChannel) },
        )
    }
}

/** Top-level comments, each with its replies when the user opened them. */
internal fun LazyListScope.comments(
    state: VideoDetailsUiState,
    actions: DetailsActions,
) {
    val summary = state.comments
    if (summary is Loadable.Loading || (summary is Loadable.Loaded && !summary.value.isDisabled)) {
        item(key = "comments-sort") {
            CommentSortChips(selected = state.commentSort, onSelect = actions.onCommentSort)
        }
    }
    when (summary) {
        null, Loadable.Loading -> {
            item(key = "comments-loading") {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        is Loadable.Failed -> {
            item(key = "comments-failed") {
                MessageBlock(stringResource(summary.error.messageRes()), onRetry = actions.onOpenComments)
            }
        }

        is Loadable.Loaded -> {
            when {
                summary.value.isDisabled -> {
                    item(key = "comments-disabled") { MessageBlock(stringResource(R.string.player_comments_disabled)) }
                }

                state.commentList.items.isEmpty() -> {
                    item(key = "comments-empty") { MessageBlock(stringResource(R.string.player_comments_empty)) }
                }

                else -> {
                    items(state.commentList.items, key = { "comment:${it.id}" }) { comment ->
                        CommentThread(comment = comment, replies = state.replies[comment.id], actions = actions)
                    }
                    loadMoreFooter(state.commentList, actions.onLoadMoreComments)
                }
            }
        }
    }
}

/** YouTube's two comment orders. "Top" is YouTube's relevance order, mostly likes and replies. */
@Composable
private fun CommentSortChips(
    selected: CommentSort,
    onSelect: (CommentSort) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CommentSort.entries.forEach { sort ->
            FilterChip(
                selected = sort == selected,
                onClick = { onSelect(sort) },
                label = {
                    Text(
                        stringResource(
                            when (sort) {
                                CommentSort.TOP -> R.string.player_comments_sort_top
                                CommentSort.NEWEST -> R.string.player_comments_sort_newest
                            },
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun CommentThread(
    comment: Comment,
    replies: RemoteList<Comment>?,
    actions: DetailsActions,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        CommentItem(comment, actions)
        val count = comment.replyCount
        if (comment.replies != null) {
            TextButton(
                onClick = { actions.onToggleReplies(comment) },
                modifier = Modifier.padding(start = REPLY_INDENT),
            ) {
                Text(
                    when {
                        replies != null -> {
                            stringResource(R.string.player_hide_replies)
                        }

                        count != null -> {
                            pluralStringResource(
                                R.plurals.player_replies,
                                count.toQuantity(),
                                formatCount(count),
                            )
                        }

                        else -> {
                            stringResource(R.string.player_show_replies)
                        }
                    },
                )
            }
        }
        if (replies != null) {
            Column(Modifier.padding(start = REPLY_INDENT), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                replies.items.forEach { reply -> CommentItem(reply, actions, avatarSize = REPLY_AVATAR_SIZE) }
                val error = replies.loadMoreError
                when {
                    replies.isLoadingMore -> {
                        CircularProgressIndicator(Modifier.size(24.dp).align(Alignment.CenterHorizontally))
                    }

                    error != null -> {
                        MessageBlock(
                            stringResource(error.messageRes()),
                            onRetry = { actions.onLoadMoreReplies(comment.id) },
                        )
                    }

                    replies.next != null -> {
                        TextButton(onClick = { actions.onLoadMoreReplies(comment.id) }) {
                            Text(stringResource(R.string.player_more_replies))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentItem(
    comment: Comment,
    actions: DetailsActions,
    avatarSize: Int = COMMENT_AVATAR_SIZE,
) {
    var expanded by rememberSaveable(comment.id) { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.clickable(
                enabled = comment.authorUrl != null,
                onClickLabel = stringResource(UiR.string.ui_open_channel),
                role = Role.Button,
            ) { comment.authorUrl?.let(actions.onOpenChannel) },
        ) { Avatar(comment.authorAvatarUrl, avatarSize) }
        Column(Modifier.weight(1f).animateContentSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (comment.isPinned) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_push_pin),
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_comment_pinned),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            CommentAuthorLine(comment)
            RichText(
                text = comment.text,
                onLink = actions.onLink,
                maxLines = if (expanded) Int.MAX_VALUE else COMMENT_LINES,
                modifier =
                    Modifier.clickable(onClickLabel = stringResource(R.string.player_show_more)) {
                        expanded =
                            !expanded
                    },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                comment.likeCount?.takeIf { it > 0 }?.let { LikeCount(it) }
                if (comment.isHeartedByUploader) {
                    Icon(
                        painter = painterResource(R.drawable.ic_favorite),
                        contentDescription = stringResource(R.string.player_comment_hearted),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentAuthorLine(comment: Comment) {
    val date =
        listOfNotNull(
            comment.uploadDate?.let { formatRelativeDate(it.epochMillis) },
            stringResource(R.string.player_comment_edited).takeIf { comment.isEdited },
        ).joinToString(" ")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .weight(1f, fill = false)
                .then(
                    if (comment.isByUploader) {
                        Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 4.dp)
                    } else {
                        Modifier
                    },
                ),
        ) {
            AuthorName(comment.authorName, comment.isAuthorVerified, MaterialTheme.typography.labelMedium)
        }
        if (date.isNotEmpty()) {
            Text(
                text = date,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** A description or a comment, with working links. HTML is YouTube's format for both. */
@Composable
private fun RichText(
    text: Description,
    onLink: (String) -> Unit,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    val currentOnLink by rememberUpdatedState(onLink)
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated =
        remember(text, linkColor) {
            when (text.format) {
                Description.Format.HTML -> {
                    AnnotatedString.fromHtml(
                        htmlString = text.text,
                        linkStyles = TextLinkStyles(SpanStyle(color = linkColor)),
                        linkInteractionListener =
                            LinkInteractionListener { link ->
                                (link as? LinkAnnotation.Url)?.let { currentOnLink(it.url) }
                            },
                    )
                }

                Description.Format.MARKDOWN, Description.Format.PLAIN_TEXT -> {
                    AnnotatedString(text.text)
                }
            }
        }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

private fun Long.toQuantity(): Int = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

private const val TITLE_LINES = 2
private const val DESCRIPTION_LINES = 3
private const val COMMENT_LINES = 6
private const val COMMENT_AVATAR_SIZE = 32
private const val REPLY_AVATAR_SIZE = 24
private val REPLY_INDENT = 44.dp
