package com.hdg.simplepipe.feature.channel

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.ui.LinkActions
import com.hdg.simplepipe.core.ui.LoadMoreEffect
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.MessageBlock
import com.hdg.simplepipe.core.ui.TopBarActions
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.VideoMenuButton
import com.hdg.simplepipe.core.ui.loadMoreFooter
import com.hdg.simplepipe.core.ui.messageRes
import com.hdg.simplepipe.core.ui.subscribersText
import com.hdg.simplepipe.core.ui.toCardData
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** A YouTube channel: header, subscription and its videos. */
@Composable
fun ChannelScreen(
    url: String,
    modifier: Modifier = Modifier,
    viewModel: ChannelViewModel = koinViewModel(key = "channel:$url") { parametersOf(url) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Also while loading or after a failure: the browser is a way out when SimplePipe cannot read it.
    TopBarActions { LinkActions(url = url, title = (state.channel as? Loadable.Loaded)?.value?.name) }
    ChannelContent(
        state = state,
        onRetry = viewModel::load,
        onLoadMore = viewModel::loadMore,
        onSubscribe = viewModel::subscribe,
        onUnsubscribe = viewModel::unsubscribe,
        modifier = modifier,
    )
}

@Composable
internal fun ChannelContent(
    state: ChannelUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onSubscribe: () -> Unit,
    onUnsubscribe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val channel = state.channel) {
        Loadable.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }

        is Loadable.Failed -> {
            MessageBlock(stringResource(channel.error.messageRes()), modifier, onRetry = onRetry)
        }

        is Loadable.Loaded -> {
            val listState = rememberLazyListState()
            LoadMoreEffect(listState = listState, canLoadMore = state.videos.canLoadMore, onLoadMore = onLoadMore)
            val playback = LocalVideoPlayback.current
            LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
                item(key = "header") {
                    Header(
                        channel = channel.value,
                        isSubscribed = state.subscriptionId != null,
                        isChangingSubscription = state.isChangingSubscription,
                        onSubscribe = onSubscribe,
                        onUnsubscribe = onUnsubscribe,
                    )
                }
                if (state.videos.items.isEmpty()) {
                    item(key = "empty") { MessageBlock(stringResource(R.string.channel_no_videos)) }
                }
                items(state.videos.items, key = { it.url }) { video ->
                    VideoCard(
                        video = video.toCardData(state.videoStates[video.url]),
                        onClick = { playback.play(state.videos.items, state.videos.items.indexOf(video)) },
                        trailing = { VideoMenuButton(video = video) },
                    )
                }
                loadMoreFooter(state.videos, onLoadMore)
            }
        }
    }
}

@Composable
private fun Header(
    channel: ChannelDetails,
    isSubscribed: Boolean,
    isChangingSubscription: Boolean,
    onSubscribe: () -> Unit,
    onUnsubscribe: () -> Unit,
) {
    Column {
        channel.bannerUrl?.let { banner ->
            AsyncImage(
                model = banner,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(BANNER_RATIO)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = channel.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (channel.isVerified) {
                        Icon(
                            painter = painterResource(R.drawable.ic_verified),
                            contentDescription = stringResource(R.string.channel_verified),
                            modifier =
                                Modifier
                                    .padding(start = 4.dp)
                                    .size(18.dp),
                        )
                    }
                }
                channel.subscriberCount?.let { count ->
                    Text(
                        text = subscribersText(count),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SubscribeButton(
            isSubscribed = isSubscribed,
            enabled = !isChangingSubscription,
            onSubscribe = onSubscribe,
            onUnsubscribe = onUnsubscribe,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
        )
        channel.description?.let { Description(it) }
    }
}

@Composable
private fun SubscribeButton(
    isSubscribed: Boolean,
    enabled: Boolean,
    onSubscribe: () -> Unit,
    onUnsubscribe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isSubscribed) {
        FilledTonalButton(onClick = onUnsubscribe, enabled = enabled, modifier = modifier) {
            Text(stringResource(R.string.channel_subscribed))
        }
    } else {
        Button(onClick = onSubscribe, enabled = enabled, modifier = modifier) {
            Text(stringResource(R.string.channel_subscribe))
        }
    }
}

@Composable
private fun Description(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_DESCRIPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel =
                        stringResource(
                            if (expanded) R.string.channel_show_less else R.string.channel_show_more,
                        ),
                ) { expanded = !expanded }
                .animateContentSize()
                .padding(16.dp),
    )
}

private const val BANNER_RATIO = 6.2f
private const val COLLAPSED_DESCRIPTION_LINES = 3
