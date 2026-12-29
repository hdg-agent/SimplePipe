package com.hdg.simplepipe.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.delay

/**
 * What the last double taps did: [seconds] skipped in one direction, so that quick repeated
 * double taps add up ("+30 s"), as in other players. [id] changes at each tap, to restart the
 * indicator's timer.
 */
@Stable
internal class SeekFeedback {
    var forward by mutableStateOf(true)
        private set
    var seconds by mutableLongStateOf(0L)
        private set
    var id by mutableIntStateOf(0)
        private set

    fun add(
        forward: Boolean,
        seconds: Long,
    ) {
        this.seconds = if (this.seconds > 0 && this.forward == forward) this.seconds + seconds else seconds
        this.forward = forward
        id++
    }

    fun clear() {
        seconds = 0
    }
}

/**
 * Taps on the video: a tap runs [onTap] (show or hide the controls), a double tap on the right
 * half seeks forward and on the left half back, by the player's increments. Seeking is off for
 * live streams ([canSeek]). Double taps make single taps wait for the double-tap timeout.
 *
 * Holding the right half runs [onHoldStart], then [onHoldEnd] when the finger lifts or the
 * gesture is interrupted (the video area leaves the screen, the system takes the touch).
 * Moving the finger while holding does nothing else, such as minimizing the player.
 */
internal fun Modifier.videoTapGestures(
    player: Player,
    canSeek: Boolean,
    feedback: SeekFeedback,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    onTap: () -> Unit,
): Modifier =
    pointerInput(player, canSeek) {
        var holding = false
        detectTapGestures(
            onTap = { onTap() },
            onLongPress = { offset ->
                if (offset.x > size.width / 2f) {
                    holding = true
                    onHoldStart()
                }
            },
            onPress = {
                try {
                    tryAwaitRelease()
                } finally {
                    if (holding) {
                        holding = false
                        onHoldEnd()
                    }
                }
            },
            onDoubleTap =
                if (canSeek) {
                    { offset: Offset ->
                        val forward = offset.x > size.width / 2f
                        if (forward) player.seekForward() else player.seekBack()
                        val incrementMs = if (forward) player.seekForwardIncrement else player.seekBackIncrement
                        feedback.add(forward, incrementMs / MILLIS_PER_SECOND)
                    }
                } else {
                    null
                },
        )
    }

/** "+10 s" or "−10 s" on the side that was double tapped, for a moment. */
@Composable
internal fun BoxScope.SeekIndicator(feedback: SeekFeedback) {
    val visible = feedback.seconds > 0
    val currentFeedback by rememberUpdatedState(feedback)
    LaunchedEffect(feedback.id) {
        if (currentFeedback.seconds > 0) {
            delay(SEEK_FEEDBACK_MS)
            currentFeedback.clear()
        }
    }
    val alignment = if (feedback.forward) Alignment.CenterEnd else Alignment.CenterStart
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(alignment).fillMaxHeight().fillMaxWidth(SIDE_FRACTION),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val text =
                stringResource(
                    if (feedback.forward) R.string.player_seek_forward_seconds else R.string.player_seek_back_seconds,
                    feedback.seconds,
                )
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier =
                    Modifier
                        .background(Color.Black.copy(alpha = INDICATOR_ALPHA), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** Remembers the double-tap feedback of a video area. */
@Composable
internal fun rememberSeekFeedback(): SeekFeedback = remember { SeekFeedback() }

private const val SEEK_FEEDBACK_MS = 700L
private const val SIDE_FRACTION = 0.4f
private const val INDICATOR_ALPHA = 0.5f
private const val MILLIS_PER_SECOND = 1000L
