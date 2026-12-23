package com.hdg.simplepipe.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import coil3.compose.AsyncImage
import org.koin.compose.viewmodel.koinViewModel
import com.hdg.simplepipe.core.ui.R as UiR

/**
 * A bar showing what plays while the user browses: tap to open the player, play or pause, or
 * close to stop and clear the queue. After a failure it says so, and play tries again. Shows
 * nothing when the queue is empty.
 */
@Composable
fun MiniPlayer(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = koinViewModel(),
) {
    val player by viewModel.player.collectAsStateWithLifecycle()
    val connected = player ?: return
    val state = rememberPlayerState(connected)
    if (state.queue.isEmpty()) return
    val position = rememberPlaybackPosition(state)
    Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Column {
            val durationMs = state.durationMs
            if (durationMs != C.TIME_UNSET && durationMs > 0) {
                LinearProgressIndicator(
                    progress = { (position.positionMs.toFloat() / durationMs).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            onClickLabel = stringResource(R.string.player_open),
                            onClick = onOpen,
                        ).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = state.metadata.artworkUri?.toString(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(80.dp).height(45.dp).clip(MaterialTheme.shapes.small),
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text =
                            state.metadata.title
                                ?.toString()
                                .orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val failed = state.error != null
                    val subtitle =
                        when {
                            failed -> stringResource(R.string.player_error_playback)
                            else -> state.metadata.artist?.toString()
                        }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (failed) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = state::togglePlayback) {
                    Icon(
                        painter = painterResource(if (state.showsPlay) R.drawable.ic_play else R.drawable.ic_pause),
                        contentDescription =
                            stringResource(if (state.showsPlay) R.string.player_play else R.string.player_pause),
                    )
                }
                IconButton(
                    onClick = {
                        connected.stop()
                        connected.clearMediaItems()
                    },
                ) {
                    Icon(
                        painterResource(UiR.drawable.ic_close),
                        contentDescription = stringResource(R.string.player_close),
                    )
                }
            }
        }
    }
}
