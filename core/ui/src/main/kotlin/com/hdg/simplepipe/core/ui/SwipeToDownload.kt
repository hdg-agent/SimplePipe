package com.hdg.simplepipe.core.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hdg.simplepipe.core.extractor.model.VideoItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * A row that downloads [video] when it is swiped to either side, then slides back into place.
 * The swipe counts from [SWIPE_THRESHOLD], which a vibration and a colour change announce. It
 * does nothing on a video already downloaded, and live videos do not move.
 *
 * The same action is in [VideoMenuButton], for those who cannot swipe.
 */
@Composable
fun SwipeToDownload(
    video: VideoItem,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val downloads = LocalVideoDownloads.current
    val threshold = with(LocalDensity.current) { SWIPE_THRESHOLD.toPx() }
    // How far the finger went. Only read when drawing, or through derived states.
    var drag by remember { mutableFloatStateOf(0f) }
    val isMoved by remember { derivedStateOf { drag != 0f } }
    val dragState = rememberDraggableState { delta -> drag += delta }
    Box(
        modifier =
            modifier.draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                enabled = video.isDownloadable,
                onDragStopped = {
                    if (abs(drag) >= threshold) {
                        launch { if (downloads.observeState(video.url).first().canStart) downloads.download(video) }
                    }
                    // Another swipe takes over from this animation.
                    dragState.drag {
                        animate(
                            initialValue = drag,
                            targetValue = 0f,
                        ) { value, _ -> dragBy(value - drag) }
                    }
                },
            ),
    ) {
        if (isMoved) {
            val isArmed by remember(threshold) { derivedStateOf { abs(drag) >= threshold } }
            val isToTheRight by remember { derivedStateOf { drag > 0 } }
            DownloadBackground(
                video = video,
                isArmed = isArmed,
                alignment = if (isToTheRight) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            modifier =
                Modifier
                    .graphicsLayer { translationX = resisted(drag, threshold) }
                    .then(if (isMoved) Modifier.background(MaterialTheme.colorScheme.background) else Modifier),
        ) {
            content()
        }
    }
}

/**
 * What the swiped row uncovers: the state of the download, or the offer to start it. It is only
 * composed during a swipe, so that a list does not observe the downloads for each of its rows.
 */
@Composable
private fun DownloadBackground(
    video: VideoItem,
    isArmed: Boolean,
    alignment: Alignment,
    modifier: Modifier = Modifier,
) {
    val action = rememberDownloadAction(video) ?: return
    val willDownload = isArmed && action.onClick != null
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(willDownload) {
        if (willDownload) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }
    val color =
        if (willDownload) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = modifier.background(color), contentAlignment = alignment) {
        CompositionLocalProvider(LocalContentColor provides contentColorFor(color)) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter =
                        painterResource(
                            if (action.onClick !=
                                null
                            ) {
                                R.drawable.ic_download
                            } else {
                                R.drawable.ic_check_circle
                            },
                        ),
                    contentDescription = null,
                )
                Text(text = stringResource(action.label), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** The row follows the finger up to [threshold], then resists: going further changes nothing. */
private fun resisted(
    drag: Float,
    threshold: Float,
): Float {
    val beyond = (abs(drag) - threshold).coerceAtLeast(0f)
    return sign(drag) * (abs(drag) - beyond + beyond * RESISTANCE)
}

private val SWIPE_THRESHOLD = 96.dp
private const val RESISTANCE = 0.2f
