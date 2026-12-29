package com.hdg.simplepipe.feature.player

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Compose state mirroring a [Player]: updated from its events, read by the player screens.
 * The position is polled separately ([rememberPlaybackPosition]) to recompose only what shows it.
 */
@Stable
internal class PlayerState(
    val player: Player,
) {
    var isPlaying by mutableStateOf(false)
        private set
    var isBuffering by mutableStateOf(false)
        private set

    /**
     * Whether the user, a call or unplugged headphones stopped a video that can go on. A video
     * stopped at its end because autoplay is off is not paused, although the player says so.
     */
    var isPaused by mutableStateOf(false)
        private set

    /** Whether the play / pause button offers to play; also true after a failure and at the end. */
    var showsPlay by mutableStateOf(true)
        private set
    var metadata by mutableStateOf(MediaMetadata.EMPTY)
        private set
    var mediaId by mutableStateOf<String?>(null)
        private set
    var queue by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var currentIndex by mutableIntStateOf(C.INDEX_UNSET)
        private set
    var hasNext by mutableStateOf(false)
        private set
    var hasPrevious by mutableStateOf(false)
        private set
    var tracks by mutableStateOf(Tracks.EMPTY)
        private set
    var parameters by mutableStateOf(player.trackSelectionParameters)
        private set

    /** Subtitle lines to show now. */
    var cues by mutableStateOf<List<Cue>>(emptyList())
        private set
    var error by mutableStateOf<PlaybackException?>(null)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    var durationMs by mutableLongStateOf(C.TIME_UNSET)
        private set
    var isLive by mutableStateOf(false)
        private set

    /** Changes on every player event, e.g. to read the position again after a seek. */
    var revision by mutableIntStateOf(0)
        private set

    /** Width / height of the video, or null while unknown (audio only, loading). */
    var aspectRatio by mutableStateOf<Float?>(null)
        private set

    /** Set by the callbacks that run before [update] for the same events. */
    private var stoppedAtEnd = false

    val listener =
        object : Player.Listener {
            override fun onPlayWhenReadyChanged(
                playWhenReady: Boolean,
                reason: Int,
            ) {
                stoppedAtEnd = reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                stoppedAtEnd = false
            }

            override fun onEvents(
                player: Player,
                events: Player.Events,
            ) {
                update(events)
            }
        }

    /** Play or pause; after a failure, tries again; at the end, plays from the start. */
    @OptIn(UnstableApi::class)
    fun togglePlayback() {
        Util.handlePlayPauseButtonAction(player)
    }

    /** Reads the player again: what [events] changed, or everything when null. */
    @OptIn(UnstableApi::class)
    fun update(events: Player.Events? = null) {
        revision++
        isPlaying = player.isPlaying
        isBuffering = player.playbackState == Player.STATE_BUFFERING
        isPaused =
            !player.playWhenReady && !stoppedAtEnd &&
            (isBuffering || player.playbackState == Player.STATE_READY)
        showsPlay = Util.shouldShowPlayButton(player)
        metadata = player.mediaMetadata
        mediaId = player.currentMediaItem?.mediaId
        // Copying the queue is the only costly read (hundreds of videos when played from the
        // feed), and events come with every subtitle line.
        if (events == null || events.contains(Player.EVENT_TIMELINE_CHANGED)) {
            queue = List(player.mediaItemCount, player::getMediaItemAt)
        }
        currentIndex = player.currentMediaItemIndex
        hasNext = player.hasNextMediaItem()
        hasPrevious = player.hasPreviousMediaItem()
        tracks = player.currentTracks
        parameters = player.trackSelectionParameters
        error = player.playerError
        cues = player.currentCues.cues
        speed = player.playbackParameters.speed
        durationMs = player.duration
        isLive = player.isCurrentMediaItemLive
        val size = player.videoSize
        aspectRatio =
            if (size.width > 0 && size.height > 0) size.width * size.pixelWidthHeightRatio / size.height else null
    }
}

@Composable
internal fun rememberPlayerState(player: Player): PlayerState {
    val state = remember(player) { PlayerState(player).apply { update() } }
    DisposableEffect(state) {
        player.addListener(state.listener)
        // What changed between the first read and the registration.
        state.update()
        onDispose { player.removeListener(state.listener) }
    }
    return state
}

/**
 * Position and buffered position in milliseconds, polled while the player plays and the app is
 * visible: nothing shows them during background playback.
 */
internal data class PlaybackPosition(
    val positionMs: Long,
    val bufferedMs: Long,
)

@Composable
internal fun rememberPlaybackPosition(state: PlayerState): PlaybackPosition {
    var position by remember(state) { mutableStateOf(state.player.position()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(state, state.revision, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            position = state.player.position()
            while (state.isPlaying && isActive) {
                delay(POSITION_POLL_MS)
                position = state.player.position()
            }
        }
    }
    return position
}

private fun Player.position() = PlaybackPosition(currentPosition, bufferedPosition)

private const val POSITION_POLL_MS = 500L
