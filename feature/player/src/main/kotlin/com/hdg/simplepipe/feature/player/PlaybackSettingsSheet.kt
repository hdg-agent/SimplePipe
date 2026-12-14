package com.hdg.simplepipe.feature.player

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.text.NumberFormat

/** Quality, audio language and speed of the playing video. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackSettingsSheet(
    state: PlayerState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = state.player
    val heights = state.tracks.videoHeights()
    val chosenHeight = state.parameters.videoHeight()
    val languages = state.tracks.audioLanguages()
    val playingLanguage = state.tracks.playingLanguage()
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            if (heights.isNotEmpty()) {
                section(R.string.player_quality)
                item(key = "quality:auto") {
                    val playing = state.tracks.playingHeight()
                    Choice(
                        label =
                            if (chosenHeight == null && playing != null) {
                                stringResource(R.string.player_quality_auto_current, "${playing}p")
                            } else {
                                stringResource(R.string.player_quality_auto)
                            },
                        selected = chosenHeight == null,
                        onClick = {
                            player.trackSelectionParameters =
                                player.trackSelectionParameters.withVideoHeight(null)
                        },
                    )
                }
                items(heights, key = { "quality:$it" }) { height ->
                    Choice(
                        label = "${height}p",
                        selected = chosenHeight == height,
                        onClick = {
                            player.trackSelectionParameters =
                                player.trackSelectionParameters.withVideoHeight(height)
                        },
                    )
                }
            }
            if (languages.isNotEmpty()) {
                section(R.string.player_audio_language)
                items(languages, key = { "audio:${it.tag}" }) { language ->
                    Choice(
                        label = language.label,
                        selected = language.tag == playingLanguage,
                        onClick = {
                            player.trackSelectionParameters =
                                player.trackSelectionParameters.withAudioLanguage(language.tag)
                        },
                    )
                }
            }
            if (!state.isLive) {
                section(R.string.player_speed)
                items(SPEEDS, key = { "speed:$it" }) { speed ->
                    Choice(
                        label = if (speed == 1f) stringResource(R.string.player_speed_normal) else speed.asSpeedLabel(),
                        selected = state.speed == speed,
                        onClick = { player.setPlaybackSpeed(speed) },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.section(title: Int) {
    item(key = "section:$title") {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = 24.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

private fun Float.asSpeedLabel(): String =
    NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(this) + "×"

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
