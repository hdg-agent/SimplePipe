package com.hdg.simplepipe.feature.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.player.NoPlayableStreamException
import com.hdg.simplepipe.core.player.toVideoItem
import com.hdg.simplepipe.core.ui.LoadMoreEffect
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.formatDuration
import com.hdg.simplepipe.core.ui.messageRes
import com.hdg.simplepipe.core.ui.toCardData
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import com.hdg.simplepipe.core.ui.R as UiR

/**
 * The player: the video with its controls, then its details (description, counts, uploader)
 * and tabs for the queue, the related videos and the comments. In landscape and in
 * picture-in-picture the video fills the screen. Leaving the screen keeps playing the audio
 * only (no video is downloaded) until the user comes back.
 */
@Composable
fun PlayerScreen(
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = koinViewModel(),
    detailsViewModel: VideoDetailsViewModel = koinViewModel(),
) {
    val player by viewModel.player.collectAsStateWithLifecycle()
    val autoPictureInPicture by viewModel.autoPictureInPicture.collectAsStateWithLifecycle()
    val details by detailsViewModel.uiState.collectAsStateWithLifecycle()
    val connected = player
    if (connected == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        val playback = LocalVideoPlayback.current
        val uriHandler = LocalUriHandler.current
        val currentOnOpenChannel by rememberUpdatedState(onOpenChannel)
        val actions =
            remember(connected, detailsViewModel, playback, uriHandler) {
                DetailsActions(
                    onRetryDetails = detailsViewModel::loadDetails,
                    onOpenComments = detailsViewModel::loadComments,
                    onLoadMoreComments = detailsViewModel::loadMoreComments,
                    onToggleReplies = detailsViewModel::toggleReplies,
                    onLoadMoreReplies = detailsViewModel::loadMoreReplies,
                    onPlayRelated = { video -> playback.play(listOf(video), startIndex = 0) },
                    onOpenChannel = { url -> currentOnOpenChannel(url) },
                    onLink = { link ->
                        val seconds =
                            detailsViewModel.uiState.value.url
                                ?.let { timestampSeconds(link, it) }
                        if (seconds != null) {
                            connected.seekTo(seconds * MILLIS_PER_SECOND)
                            connected.play()
                        } else {
                            openOutside(uriHandler, link)
                        }
                    },
                )
            }
        PlayerContent(
            player = connected,
            autoPictureInPicture = autoPictureInPicture,
            details = details,
            actions = actions,
            onShowVideo = detailsViewModel::show,
            modifier = modifier,
        )
    }
}

/** Opens [link] in the app that handles it; does nothing when no app does. */
private fun openOutside(
    uriHandler: UriHandler,
    link: String,
) {
    try {
        uriHandler.openUri(link)
    } catch (_: IllegalArgumentException) {
        // No app can open the link.
    }
}

@Composable
private fun PlayerContent(
    player: Player,
    autoPictureInPicture: Boolean,
    details: VideoDetailsUiState,
    actions: DetailsActions,
    onShowVideo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberPlayerState(player)
    val currentOnShowVideo by rememberUpdatedState(onShowVideo)
    LaunchedEffect(state.mediaId) {
        state.mediaId?.let(currentOnShowVideo)
    }
    val isInPictureInPicture = rememberIsInPictureInPicture()
    val windowSize = LocalWindowInfo.current.containerSize
    val isLandscape = windowSize.width > windowSize.height
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    VideoWhileVisibleEffect(player, isInPictureInPicture)
    ImmersiveEffect(enabled = isLandscape && state.queue.isNotEmpty())
    NotificationPermissionEffect()
    PictureInPictureEffect(
        enabled = autoPictureInPicture && state.isPlaying && state.aspectRatio != null,
        aspectRatio = state.aspectRatio,
    )

    when {
        isInPictureInPicture -> {
            VideoArea(state, modifier.fillMaxSize(), showControls = false)
        }

        state.queue.isEmpty() -> {
            Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.player_nothing_playing), style = MaterialTheme.typography.bodyLarge)
            }
        }

        isLandscape -> {
            VideoArea(
                state = state,
                modifier = modifier.fillMaxSize().background(Color.Black),
                onOpenSettings = { settingsOpen = true },
            )
        }

        else -> {
            Column(modifier.fillMaxSize()) {
                VideoArea(
                    state = state,
                    modifier = Modifier.fillMaxWidth().aspectRatio(VIDEO_AREA_RATIO).background(Color.Black),
                    onOpenSettings = { settingsOpen = true },
                )
                DetailsList(state = state, details = details, actions = actions, modifier = Modifier.weight(1f))
            }
        }
    }

    if (settingsOpen) {
        PlaybackSettingsSheet(state = state, onDismiss = { settingsOpen = false })
    }
}

/**
 * Downloads video only while the screen is visible (picture-in-picture included); otherwise
 * the player keeps playing the audio. Closing the picture-in-picture window pauses.
 */
@Composable
private fun VideoWhileVisibleEffect(
    player: Player,
    isInPictureInPicture: Boolean,
) {
    val wasInPictureInPicture by rememberUpdatedState(isInPictureInPicture)
    LifecycleStartEffect(player) {
        player.trackSelectionParameters = player.trackSelectionParameters.withVideoDisabled(false)
        onStopOrDispose {
            player.trackSelectionParameters = player.trackSelectionParameters.withVideoDisabled(true)
            if (wasInPictureInPicture) player.pause()
        }
    }
}

/** Hides the system bars while the video fills the screen; a swipe shows them for a moment. */
@Composable
private fun ImmersiveEffect(enabled: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, enabled) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** Asks once for the notification that controls background playback (Android 13+). */
@Composable
private fun NotificationPermissionEffect() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoArea(
    state: PlayerState,
    modifier: Modifier = Modifier,
    showControls: Boolean = true,
    onOpenSettings: () -> Unit = {},
) {
    var controlsVisible by remember { mutableStateOf(true) }
    // Controls hide after a few seconds of playback.
    LaunchedEffect(controlsVisible, state.isPlaying) {
        if (controlsVisible && state.isPlaying) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }
    Box(
        modifier =
            modifier.clickable(
                enabled = showControls,
                onClickLabel =
                    stringResource(
                        if (controlsVisible) R.string.player_hide_controls else R.string.player_show_controls,
                    ),
            ) { controlsVisible = !controlsVisible },
        contentAlignment = Alignment.Center,
    ) {
        val ratio = state.aspectRatio
        if (ratio != null) {
            PlayerSurface(
                player = state.player,
                surfaceType = SURFACE_TYPE_SURFACE_VIEW,
                modifier = Modifier.aspectRatio(ratio),
            )
        } else {
            // Audio only or loading: show the thumbnail.
            AsyncImage(
                model = state.metadata.artworkUri?.toString(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Subtitles(
            cues = state.cues,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = SUBTITLES_BOTTOM_PADDING),
        )
        val error = state.error
        when {
            error != null -> {
                ErrorOverlay(error, onRetry = { state.player.prepare() })
            }

            showControls -> {
                AnimatedVisibility(visible = controlsVisible || !state.isPlaying, enter = fadeIn(), exit = fadeOut()) {
                    Controls(state = state, onOpenSettings = onOpenSettings)
                }
                if (state.isBuffering && !controlsVisible) CircularProgressIndicator(color = Color.White)
            }
        }
    }
}

@Composable
private fun Controls(
    state: PlayerState,
    onOpenSettings: () -> Unit,
) {
    val player = state.player
    val activity = LocalActivity.current
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA))) {
        Row(Modifier.align(Alignment.TopEnd)) {
            if (activity != null && state.aspectRatio != null) {
                ControlButton(R.drawable.ic_picture_in_picture, R.string.player_picture_in_picture) {
                    activity.enterPictureInPicture(state.aspectRatio)
                }
            }
            ControlButton(R.drawable.ic_tune, R.string.player_settings, onClick = onOpenSettings)
        }
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlButton(R.drawable.ic_skip_previous, R.string.player_previous, enabled = state.hasPrevious) {
                player.seekToPreviousMediaItem()
            }
            ControlButton(
                R.drawable.ic_fast_rewind,
                R.string.player_seek_back,
                enabled = !state.isLive,
            ) { player.seekBack() }
            if (state.isBuffering) {
                Box(Modifier.size(PLAY_BUTTON_SIZE), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else {
                FilledIconButton(
                    onClick = { if (state.isPlaying) player.pause() else player.play() },
                    modifier = Modifier.size(PLAY_BUTTON_SIZE),
                ) {
                    Icon(
                        painter = painterResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription =
                            stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
                    )
                }
            }
            ControlButton(R.drawable.ic_fast_forward, R.string.player_seek_forward, enabled = !state.isLive) {
                player.seekForward()
            }
            ControlButton(
                R.drawable.ic_skip_next,
                R.string.player_next,
                enabled = state.hasNext,
            ) { player.seekToNextMediaItem() }
        }
        if (!state.isLive) {
            SeekBar(state = state, modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp))
        }
    }
}

@Composable
private fun ControlButton(
    icon: Int,
    description: Int,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White, disabledContentColor = Color.Gray),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(description))
    }
}

@Composable
private fun SeekBar(
    state: PlayerState,
    modifier: Modifier = Modifier,
) {
    val position = rememberPlaybackPosition(state)
    val durationMs = state.durationMs.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
    // While dragging, the thumb follows the finger; the player seeks on release.
    var dragMs by remember { mutableStateOf<Long?>(null) }
    val shownMs = dragMs ?: position.positionMs
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            formatDuration(shownMs / MILLIS_PER_SECOND),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
        val positionLabel = stringResource(R.string.player_position)
        val positionState =
            stringResource(
                R.string.player_position_state,
                formatDuration(shownMs.coerceIn(0, durationMs) / MILLIS_PER_SECOND),
                formatDuration(durationMs / MILLIS_PER_SECOND),
            )
        Slider(
            value = shownMs.coerceIn(0, durationMs).toFloat(),
            onValueChange = { dragMs = it.toLong() },
            onValueChangeFinished = {
                dragMs?.let(state.player::seekTo)
                dragMs = null
            },
            valueRange = 0f..durationMs.toFloat(),
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .semantics {
                        contentDescription = positionLabel
                        stateDescription = positionState
                    },
        )
        Text(
            formatDuration(durationMs / MILLIS_PER_SECOND),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun ErrorOverlay(
    error: PlaybackException,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = ERROR_SCRIM_ALPHA)).padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(error.messageRes()), color = Color.White, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onRetry) { Text(stringResource(UiR.string.ui_retry)) }
    }
}

@Composable
private fun DetailsList(
    state: PlayerState,
    details: VideoDetailsUiState,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
) {
    val tabs =
        buildList {
            if (state.queue.size > 1) add(DetailsTab.QUEUE)
            add(DetailsTab.RELATED)
            add(DetailsTab.COMMENTS)
        }
    var chosenTab by rememberSaveable { mutableStateOf<DetailsTab?>(null) }
    val tab = chosenTab?.takeIf { it in tabs } ?: tabs.first()
    val currentOnOpenComments by rememberUpdatedState(actions.onOpenComments)
    LaunchedEffect(tab, details.url) {
        if (tab == DetailsTab.COMMENTS) currentOnOpenComments()
    }
    val listState = rememberLazyListState()
    LoadMoreEffect(
        listState = listState,
        canLoadMore = tab == DetailsTab.COMMENTS && details.commentList.canLoadMore,
        onLoadMore = actions.onLoadMoreComments,
    )
    val current = state.queue.getOrNull(state.currentIndex)?.toVideoItem()
    LazyColumn(state = listState, modifier = modifier) {
        item(key = "header") {
            DetailsHeader(
                title =
                    state.metadata.title
                        ?.toString()
                        .orEmpty(),
                uploader = state.metadata.artist?.toString(),
                uploaderUrl = current?.uploaderUrl,
                details = details.details,
                actions = actions,
            )
        }
        item(key = "tabs") {
            DetailsTabs(
                tabs = tabs,
                selected = tab,
                commentCount = (details.comments as? Loadable.Loaded)?.value?.count,
                onSelect = { chosenTab = it },
            )
        }
        when (tab) {
            DetailsTab.QUEUE -> queue(state)
            DetailsTab.RELATED -> relatedVideos(details.details, actions)
            DetailsTab.COMMENTS -> comments(details, actions)
        }
    }
}

private fun LazyListScope.queue(state: PlayerState) {
    itemsIndexed(state.queue, key = { index, item -> "$index:${item.mediaId}" }) { index, item ->
        val current = index == state.currentIndex
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (current) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(4.dp))
            VideoCard(
                video = item.toVideoItem().toCardData(),
                onClick = { if (!current) state.player.seekToDefaultPosition(index) },
            )
        }
    }
}

/** A message for a playback failure, as specific as the cause allows. */
private fun PlaybackException.messageRes(): Int {
    val causes = generateSequence<Throwable>(cause) { it.cause }.toList()
    causes.firstNotNullOfOrNull { it as? ExtractionException }?.let { return it.messageRes() }
    if (causes.any { it is NoPlayableStreamException }) return R.string.player_error_no_stream
    return when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        -> R.string.player_error_network

        else -> R.string.player_error_playback
    }
}

private const val VIDEO_AREA_RATIO = 16f / 9f
private const val CONTROLS_TIMEOUT_MS = 3_000L
private val SUBTITLES_BOTTOM_PADDING = 24.dp
private const val SCRIM_ALPHA = 0.4f
private const val ERROR_SCRIM_ALPHA = 0.7f
private const val MILLIS_PER_SECOND = 1000L
private val PLAY_BUTTON_SIZE = 56.dp
