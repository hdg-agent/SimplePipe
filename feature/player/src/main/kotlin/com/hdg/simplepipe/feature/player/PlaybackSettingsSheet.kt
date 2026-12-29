package com.hdg.simplepipe.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.subtitleLanguageChoices
import com.hdg.simplepipe.core.data.settings.subtitleLanguageLabel
import com.hdg.simplepipe.core.player.videoHeight
import com.hdg.simplepipe.core.player.withVideoHeight
import com.hdg.simplepipe.core.ui.ChoiceRow
import com.hdg.simplepipe.core.ui.SwitchRow
import java.text.NumberFormat

/** [PlaybackSettings] in a bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackSettingsSheet(
    state: PlayerState,
    subtitleLanguage: String?,
    onSubtitleLanguage: (String?) -> Unit,
    autoplayNext: Boolean,
    onAutoplayNext: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        PlaybackSettings(state, subtitleLanguage, onSubtitleLanguage, autoplayNext, onAutoplayNext)
    }
}

/**
 * Quality, audio language, subtitles and speed of the playing video, each in a drop-down list.
 * [subtitleLanguage] is the default subtitle language of the settings; choosing another one here
 * changes that setting, and the video gets YouTube's translation when it has no subtitles in
 * that language. [autoplayNext] is a setting too: whether the next video of the queue follows.
 */
@Composable
internal fun PlaybackSettings(
    state: PlayerState,
    subtitleLanguage: String?,
    onSubtitleLanguage: (String?) -> Unit,
    autoplayNext: Boolean,
    onAutoplayNext: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = state.player
    // The sheet's own color shows behind the rows.
    val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    Column(modifier.verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
        val heights = state.tracks.videoHeights()
        if (heights.isNotEmpty()) {
            val chosenHeight = state.parameters.videoHeight()
            val playingHeight = state.tracks.playingHeight().takeIf { chosenHeight == null }
            ChoiceRow(
                title = stringResource(R.string.player_quality),
                options = listOf<Int?>(null) + heights,
                selected = chosenHeight,
                label = { height -> qualityLabel(height, playingHeight) },
                onSelect = { height ->
                    player.trackSelectionParameters = player.trackSelectionParameters.withVideoHeight(height)
                },
                colors = colors,
            )
        }
        if (!state.isLive) {
            ChoiceRow(
                title = stringResource(R.string.player_speed),
                options = Settings.SPEED_CHOICES,
                selected = state.speed,
                label = { if (it == 1f) stringResource(R.string.player_speed_normal) else it.asSpeedLabel() },
                onSelect = player::setPlaybackSpeed,
                colors = colors,
            )
        }
        SwitchRow(
            title = stringResource(R.string.player_autoplay_next),
            summary = stringResource(R.string.player_autoplay_next_summary),
            checked = autoplayNext,
            onCheckedChange = onAutoplayNext,
            colors = colors,
        )
        val languages = state.tracks.audioLanguages()
        if (languages.isNotEmpty()) {
            ChoiceRow(
                title = stringResource(R.string.player_audio_language),
                options = languages,
                selected = languages.firstOrNull { it.tag == state.tracks.playingLanguage() },
                label = { it?.label ?: stringResource(R.string.player_audio_default) },
                onSelect = { language ->
                    player.trackSelectionParameters =
                        player.trackSelectionParameters.withAudioLanguage(language?.tag)
                },
                colors = colors,
            )
        }
        val subtitles = state.tracks.subtitles()
        if (subtitles.isNotEmpty()) {
            ChoiceRow(
                title = stringResource(R.string.player_subtitles),
                options = listOf<SubtitleOption?>(null) + subtitles,
                selected = subtitles.firstOrNull { it.group == state.tracks.playingSubtitles() },
                label = { subtitleLabel(it) },
                onSelect = { option ->
                    player.trackSelectionParameters = player.trackSelectionParameters.withSubtitles(option)
                },
                colors = colors,
            )
            ChoiceRow(
                title = stringResource(R.string.player_subtitle_language),
                options = listOf<String?>(null) + subtitleLanguageChoices().map { it.tag },
                selected = subtitleLanguage,
                label = { tag ->
                    tag?.let { subtitleLanguageLabel(it) } ?: stringResource(R.string.player_subtitle_language_none)
                },
                onSelect = onSubtitleLanguage,
                colors = colors,
            )
        }
    }
}

/** "720p", or "Auto" for null, with the [playing] height once it is known. */
@Composable
private fun qualityLabel(
    height: Int?,
    playing: Int?,
): String =
    when {
        height != null -> "${height}p"
        playing != null -> stringResource(R.string.player_quality_auto_current, "${playing}p")
        else -> stringResource(R.string.player_quality_auto)
    }

@Composable
private fun subtitleLabel(option: SubtitleOption?): String =
    when {
        option == null -> stringResource(R.string.player_subtitles_off)
        option.isTranslated -> stringResource(R.string.player_subtitles_translated, option.label)
        option.isAutoGenerated -> stringResource(R.string.player_subtitles_auto, option.label)
        else -> option.label
    }

internal fun Float.asSpeedLabel(): String =
    NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(this) + "×"
