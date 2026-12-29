package com.hdg.simplepipe.feature.player

import android.Manifest
import android.content.ClipData
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.player.NoPlayableStreamException
import com.hdg.simplepipe.core.player.SpeedBoost
import com.hdg.simplepipe.core.player.toVideoItem
import com.hdg.simplepipe.core.ui.ExternalLinks
import com.hdg.simplepipe.core.ui.LoadMoreEffect
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.VideoCard
import com.hdg.simplepipe.core.ui.formatDuration
import com.hdg.simplepipe.core.ui.messageRes
import com.hdg.simplepipe.core.ui.rememberLinkOpener
import com.hdg.simplepipe.core.ui.toCardData
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import com.hdg.simplepipe.core.ui.R as UiR

/**
 * The player: the video with its controls, then its details (description, counts, uploader)
 * and tabs for the queue, the related videos and the comments. In landscape and in
 * picture-in-picture the video fills the screen, camera cutout included. Leaving the screen
 * keeps playing the audio only (no video is downloaded) until the user comes back. Swiping the
 * video down calls [onMinimize], which returns to the previous screen with the mini player.
 */
@Composable
fun PlayerScreen(
    onOpenChannel: (String) -> Unit,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = koinViewModel(),
    detailsViewModel: VideoDetailsViewModel = koinViewModel(),
) {
    val player by viewModel.player.collectAsStateWithLifecycle()
    val autoPictureInPicture by viewModel.autoPictureInPicture.collectAsStateWithLifecycle()
    val subtitleLanguage by viewModel.subtitleLanguage.collectAsStateWithLifecycle()
    val autoplayNext by viewModel.autoplayNext.collectAsStateWithLifecycle()
    val ambientMode by viewModel.ambientMode.collectAsStateWithLifecycle()
    val details by detailsViewModel.uiState.collectAsStateWithLifecycle()
    val connected = player
    if (connected == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        val playback = LocalVideoPlayback.current
        val linkOpener = rememberLinkOpener()
        val currentOnOpenChannel by rememberUpdatedState(onOpenChannel)
        val actions =
            remember(connected, detailsViewModel, playback, linkOpener) {
                DetailsActions(
                    onRetryDetails = detailsViewModel::loadDetails,
                    onOpenComments = detailsViewModel::loadComments,
                    onCommentSort = detailsViewModel::setCommentSort,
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
                            linkOpener.open(link)
                        }
                    },
                )
            }
        PlayerContent(
            player = connected,
            autoPictureInPicture = autoPictureInPicture,
            speedBoost = viewModel.speedBoost,
            ambientMode = ambientMode,
            subtitleLanguage = subtitleLanguage,
            onSubtitleLanguage = viewModel::setSubtitleLanguage,
            autoplayNext = autoplayNext,
            onAutoplayNext = viewModel::setAutoplayNext,
            details = details,
            actions = actions,
            onShowVideo = detailsViewModel::show,
            onMinimize = onMinimize,
            modifier = modifier,
        )
    }
}

@Composable
private fun PlayerContent(
    player: Player,
    speedBoost: SpeedBoost,
    autoPictureInPicture: Boolean,
    ambientMode: Boolean,
    subtitleLanguage: String?,
    onSubtitleLanguage: (String?) -> Unit,
    autoplayNext: Boolean,
    onAutoplayNext: (Boolean) -> Unit,
    details: VideoDetailsUiState,
    actions: DetailsActions,
    onShowVideo: (String) -> Unit,
    onMinimize: () -> Unit,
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
    val onToggleFullscreen = rememberFullscreenToggle(isFullscreen = isLandscape)
    var stretched by rememberSaveable { mutableStateOf(false) }
    val ambientState = rememberAmbientState()
    val display =
        VideoDisplay(
            stretched = stretched,
            onToggleStretch = { stretched = !stretched },
            ambient = ambientState.takeIf { ambientMode },
        )

    VideoWhileVisibleEffect(player, isInPictureInPicture)
    ImmersiveEffect(enabled = isLandscape && state.queue.isNotEmpty())
    NotificationPermissionEffect()
    PictureInPictureEffect(
        enabled = autoPictureInPicture && state.isPlaying && state.aspectRatio != null,
        aspectRatio = state.aspectRatio,
    )

    when {
        isInPictureInPicture -> {
            VideoArea(state, speedBoost, modifier.fillMaxSize(), showControls = false)
        }

        state.queue.isEmpty() -> {
            Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.player_nothing_playing), style = MaterialTheme.typography.bodyLarge)
            }
        }

        isLandscape -> {
            SwipeDownToMinimize(onMinimize = onMinimize, modifier = modifier.fillMaxSize()) { drag ->
                VideoArea(
                    state = state,
                    speedBoost = speedBoost,
                    modifier = drag.fillMaxSize().background(Color.Black),
                    onOpenSettings = { settingsOpen = true },
                    fullscreen = FullscreenButton(isFullscreen = true, onToggle = onToggleFullscreen),
                    display = display,
                )
            }
        }

        else -> {
            SwipeDownToMinimize(onMinimize = onMinimize, modifier = modifier.fillMaxSize()) { drag ->
                Column(Modifier.fillMaxSize()) {
                    VideoArea(
                        state = state,
                        speedBoost = speedBoost,
                        modifier = drag.fillMaxWidth().aspectRatio(VIDEO_AREA_RATIO).background(Color.Black),
                        onOpenSettings = { settingsOpen = true },
                        fullscreen = FullscreenButton(isFullscreen = false, onToggle = onToggleFullscreen),
                        display = display,
                    )
                    if (ambientMode && !stretched) {
                        AmbientHalo(ambientState, Modifier.fillMaxWidth().height(AMBIENT_HALO_HEIGHT))
                    }
                    DetailsList(state = state, details = details, actions = actions, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    if (settingsOpen) {
        PlaybackSettingsSheet(
            state = state,
            subtitleLanguage = subtitleLanguage,
            onSubtitleLanguage = onSubtitleLanguage,
            autoplayNext = autoplayNext,
            onAutoplayNext = onAutoplayNext,
            onDismiss = { settingsOpen = false },
        )
    }
}

/**
 * Follows a downward drag on the video: the screen slides down with the finger and fades, and
 * past [MINIMIZE_DISTANCE] (or after a fling) [onMinimize] runs; otherwise it slides back.
 * [content] receives the modifier that makes its video draggable, so that the details list
 * keeps its own scrolling. Accessibility services get a "minimize" action instead.
 */
@Composable
private fun SwipeDownToMinimize(
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (drag: Modifier) -> Unit,
) {
    val distance = with(LocalDensity.current) { MINIMIZE_DISTANCE.toPx() }
    var offset by remember { mutableFloatStateOf(0f) }
    val currentOnMinimize by rememberUpdatedState(onMinimize)
    val minimizeLabel = stringResource(R.string.player_minimize)
    val dragState = rememberDraggableState { delta -> offset = (offset + delta).coerceAtLeast(0f) }
    val drag =
        Modifier.draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            onDragStopped = { velocity ->
                if (offset >= distance || velocity >= MINIMIZE_FLING_VELOCITY) {
                    currentOnMinimize()
                } else {
                    animate(initialValue = offset, targetValue = 0f) { value, _ -> offset = value }
                }
            },
        )
    Box(
        modifier =
            modifier
                .graphicsLayer {
                    translationY = offset
                    alpha = 1f - (offset / distance * MINIMIZE_FADE).coerceIn(0f, MINIMIZE_FADE)
                }.semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(minimizeLabel) {
                                currentOnMinimize()
                                true
                            },
                        )
                },
    ) {
        content(drag)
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
    speedBoost: SpeedBoost,
    modifier: Modifier = Modifier,
    showControls: Boolean = true,
    onOpenSettings: () -> Unit = {},
    fullscreen: FullscreenButton? = null,
    display: VideoDisplay = VideoDisplay(),
) {
    val controls = rememberControlsVisibility(state)
    val seekFeedback = rememberSeekFeedback()
    var boosted by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val toggleLabel =
        stringResource(if (controls.isVisible) R.string.player_hide_controls else R.string.player_show_controls)
    Box(
        modifier =
            if (showControls) {
                modifier
                    .videoTapGestures(
                        player = state.player,
                        canSeek = !state.isLive,
                        feedback = seekFeedback,
                        onHoldStart = {
                            boosted = speedBoost.start(state.player)
                            if (boosted) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onHoldEnd = {
                            speedBoost.stop()
                            boosted = false
                        },
                        onTap = controls::toggle,
                    ).semantics {
                        onClick(label = toggleLabel) {
                            controls.toggle()
                            true
                        }
                    }
            } else {
                modifier
            },
        contentAlignment = Alignment.Center,
    ) {
        val ambient = display.ambient
        val scale = if (display.stretched) ContentScale.Crop else ContentScale.Fit
        // The surface must exist before the first frame: the player only reports the video
        // size once it renders a frame, and renders none without a surface.
        val presentation = rememberPresentationState(state.player)
        val surfaceModifier =
            Modifier
                .fillMaxSize()
                .resizeWithContentScale(scale, presentation.videoSizeDp)
                .keepScreenOnDuringPlayback(state)
        if (ambient != null && showControls) {
            if (!display.stretched) AmbientGlow(ambient, Modifier.matchParentSize())
            AmbientPlayerSurface(state.player, ambient, isPlaying = state.isPlaying, modifier = surfaceModifier)
        } else {
            PlayerSurface(player = state.player, surfaceType = SURFACE_TYPE_SURFACE_VIEW, modifier = surfaceModifier)
        }
        if (presentation.coverSurface) {
            // Audio only, or no frame yet: show the thumbnail.
            AsyncImage(
                model = state.metadata.artworkUri?.toString(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        }
        Subtitles(
            cues = state.cues,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = SUBTITLES_BOTTOM_PADDING),
        )
        // In full screen the video goes under the camera cutout; what is read or pressed does not.
        val overlayInsets =
            if (fullscreen?.isFullscreen == true) WindowInsets.displayCutout else WindowInsets(0, 0, 0, 0)
        val error = state.error
        when {
            error != null -> {
                ErrorOverlay(
                    error = error,
                    videoUrl = state.mediaId,
                    insets = overlayInsets,
                    onRetry = { state.player.prepare() },
                )
            }

            showControls -> {
                SeekIndicator(seekFeedback)
                AnimatedVisibility(visible = controls.isVisible, enter = fadeIn(), exit = fadeOut()) {
                    Controls(
                        state = state,
                        onOpenSettings = onOpenSettings,
                        fullscreen = fullscreen,
                        display = display,
                        insets = overlayInsets,
                        onScrub = { controls.isScrubbing = it },
                    )
                }
                SpeedBoostIndicator(visible = boosted)
                if (state.isBuffering && !controls.isVisible) CircularProgressIndicator(color = Color.White)
            }
        }
    }
}

/**
 * How the video fills its area: [stretched] crops it to fill the area (no bars), and
 * [onToggleStretch] switches; [ambient] is the ambient mode's state, or null when it is off.
 */
private class VideoDisplay(
    val stretched: Boolean = false,
    val onToggleStretch: (() -> Unit)? = null,
    val ambient: AmbientState? = null,
)

@Composable
private fun Controls(
    state: PlayerState,
    onOpenSettings: () -> Unit,
    fullscreen: FullscreenButton?,
    display: VideoDisplay,
    insets: WindowInsets,
    onScrub: (Boolean) -> Unit,
) {
    val player = state.player
    val activity = LocalActivity.current
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA))) {
        Row(Modifier.align(Alignment.TopEnd).windowInsetsPadding(insets)) {
            display.onToggleStretch?.let { onToggle ->
                ControlButton(
                    icon = if (display.stretched) R.drawable.ic_fit_screen else R.drawable.ic_crop_free,
                    description = if (display.stretched) R.string.player_fit else R.string.player_stretch,
                    onClick = onToggle,
                )
            }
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
                    onClick = state::togglePlayback,
                    modifier = Modifier.size(PLAY_BUTTON_SIZE),
                ) {
                    Icon(
                        painter = painterResource(if (state.showsPlay) R.drawable.ic_play else R.drawable.ic_pause),
                        contentDescription =
                            stringResource(if (state.showsPlay) R.string.player_play else R.string.player_pause),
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
        Row(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(insets)
                    .padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The seek bar is absent for live streams and until the duration is known.
            Box(Modifier.weight(1f)) {
                if (!state.isLive) SeekBar(state = state, onScrub = onScrub)
            }
            if (fullscreen?.onToggle != null) {
                ControlButton(
                    icon = if (fullscreen.isFullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen,
                    description =
                        if (fullscreen.isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen,
                    onClick = fullscreen.onToggle,
                )
            }
        }
    }
}

/** The fullscreen button's state; [onToggle] is null where the orientation cannot be changed. */
private class FullscreenButton(
    val isFullscreen: Boolean,
    val onToggle: (() -> Unit)?,
)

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
    onScrub: (Boolean) -> Unit,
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
            onValueChange = {
                dragMs = it.toLong()
                onScrub(true)
            },
            onValueChangeFinished = {
                dragMs?.let(state.player::seekTo)
                dragMs = null
                onScrub(false)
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

/**
 * A playback failure: what happened in plain words, then the technical reason (selectable and
 * copyable, for bug reports), a retry button and, as a way out, the video in the browser.
 */
@Composable
private fun ErrorOverlay(
    error: PlaybackException,
    videoUrl: String?,
    insets: WindowInsets,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val details = error.details()
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = ERROR_SCRIM_ALPHA))
                .windowInsetsPadding(insets)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(error.messageRes()),
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        SelectionContainer {
            Text(
                details,
                color = Color.White.copy(alpha = ERROR_DETAILS_ALPHA),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = ERROR_DETAILS_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Row {
            TextButton(onClick = onRetry) { Text(stringResource(UiR.string.ui_retry)) }
            TextButton(
                onClick = {
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(ERROR_CLIP_LABEL, details)))
                    }
                },
            ) { Text(stringResource(R.string.player_error_copy)) }
            if (videoUrl != null) {
                TextButton(onClick = { ExternalLinks.openInBrowser(context, videoUrl) }) {
                    Text(stringResource(R.string.player_browser))
                }
            }
        }
    }
}

/**
 * The technical reason of a failure: the error code and the cause's message. The player runs in
 * the playback service, and the session only passes on the outermost cause's message, which
 * names the whole chain (`ResolutionException`).
 */
private fun PlaybackException.details(): String =
    buildString {
        append(errorCodeName).append(" (").append(errorCode).append(')')
        val reason = cause?.message?.takeIf(String::isNotBlank) ?: message?.takeIf(String::isNotBlank)
        if (reason != null) append('\n').append(reason)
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
                video = current,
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

/**
 * A message for a playback failure, as specific as the cause allows. Causes that crossed the
 * media session are rebuilt without their own causes, so their message, which names the whole
 * chain, is searched too.
 */
private fun PlaybackException.messageRes(): Int {
    val causes = generateSequence<Throwable>(cause) { it.cause }.toList()
    causes.firstNotNullOfOrNull { it as? ExtractionException }?.let { return it.messageRes() }
    if (causes.any { it is NoPlayableStreamException }) return R.string.player_error_no_stream
    val text = causes.joinToString(" ") { it.message.orEmpty() }
    NAMED_CAUSES.entries.firstOrNull { (name, _) -> text.contains("$name:") }?.let { return it.value }
    return when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        -> R.string.player_error_network

        else -> R.string.player_error_playback
    }
}

private const val VIDEO_AREA_RATIO = 16f / 9f
private val AMBIENT_HALO_HEIGHT = 24.dp
private val SUBTITLES_BOTTOM_PADDING = 24.dp
private const val SCRIM_ALPHA = 0.4f
private const val ERROR_SCRIM_ALPHA = 0.7f
private val MINIMIZE_DISTANCE = 120.dp

/** Pixels per second; a quick flick minimizes even if the finger moved little. */
private const val MINIMIZE_FLING_VELOCITY = 2_000f

/** Opacity lost once the drag reaches [MINIMIZE_DISTANCE]. */
private const val MINIMIZE_FADE = 0.5f
private const val ERROR_DETAILS_ALPHA = 0.8f
private const val ERROR_DETAILS_MAX_LINES = 4
private const val ERROR_CLIP_LABEL = "SimplePipe playback error"

/** Causes recognized by the names `describeChain` writes, most specific first. */
private val NAMED_CAUSES =
    linkedMapOf(
        "NoPlayableStreamException" to R.string.player_error_no_stream,
        "BlockedByYouTube" to UiR.string.ui_error_blocked,
        "AgeRestricted" to UiR.string.ui_error_age_restricted,
        "NotInCountry" to UiR.string.ui_error_not_in_country,
        "PaidOrMembersOnly" to UiR.string.ui_error_paid,
        "Unavailable" to UiR.string.ui_error_unavailable,
        "Parsing" to UiR.string.ui_error_parsing,
        "Network" to UiR.string.ui_error_network,
    )
private const val MILLIS_PER_SECOND = 1000L
private val PLAY_BUTTON_SIZE = 56.dp
