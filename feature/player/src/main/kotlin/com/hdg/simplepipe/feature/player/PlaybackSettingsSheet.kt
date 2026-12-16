package com.hdg.simplepipe.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.subtitleLanguageChoices
import com.hdg.simplepipe.core.data.settings.subtitleLanguageLabel
import com.hdg.simplepipe.core.player.videoHeight
import com.hdg.simplepipe.core.player.withVideoHeight
import java.text.NumberFormat

/**
 * Quality, audio language, subtitles and speed of the playing video. [subtitleLanguage] is the
 * default subtitle language of the settings; choosing another one here changes that setting, and
 * the video gets YouTube's translation when it has no subtitles in that language.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackSettingsSheet(
    state: PlayerState,
    subtitleLanguage: String?,
    onSubtitleLanguage: (String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var languagesOpen by rememberSaveable { mutableStateOf(false) }
    val player = state.player
    val heights = state.tracks.videoHeights()
    val chosenHeight = state.parameters.videoHeight()
    val languages = state.tracks.audioLanguages()
    val playingLanguage = state.tracks.playingLanguage()
    val subtitles = state.tracks.subtitles()
    val playingSubtitles = state.tracks.playingSubtitles()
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
            if (subtitles.isNotEmpty()) {
                section(R.string.player_subtitles)
                item(key = "subtitles:off") {
                    Choice(
                        label = stringResource(R.string.player_subtitles_off),
                        selected = playingSubtitles == null,
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters.withSubtitles(null)
                        },
                    )
                }
                itemsIndexed(subtitles, key = { index, _ -> "subtitles:$index" }) { _, option ->
                    Choice(
                        label =
                            when {
                                option.isTranslated -> {
                                    stringResource(
                                        R.string.player_subtitles_translated,
                                        option.label,
                                    )
                                }

                                option.isAutoGenerated -> {
                                    stringResource(R.string.player_subtitles_auto, option.label)
                                }

                                else -> {
                                    option.label
                                }
                            },
                        selected = option.group == playingSubtitles,
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters.withSubtitles(option)
                        },
                    )
                }
                subtitleLanguages(
                    selected = subtitleLanguage,
                    expanded = languagesOpen,
                    onExpand = { languagesOpen = !languagesOpen },
                    onSelect = onSubtitleLanguage,
                )
            }
            if (!state.isLive) {
                section(R.string.player_speed)
                items(Settings.SPEED_CHOICES, key = { "speed:$it" }) { speed ->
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

/**
 * The default subtitle language, folded behind one row: picking a language the video lacks adds
 * YouTube's translation into it.
 */
private fun LazyListScope.subtitleLanguages(
    selected: String?,
    expanded: Boolean,
    onExpand: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    item(key = "subtitle-language") {
        val current =
            selected?.let { subtitleLanguageLabel(it) } ?: stringResource(R.string.player_subtitle_language_none)
        val icon = if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more
        val actionLabel =
            stringResource(
                if (expanded) R.string.player_subtitle_language_hide else R.string.player_subtitle_language_show,
            )
        ListItem(
            headlineContent = { Text(stringResource(R.string.player_subtitle_language)) },
            supportingContent = { Text(current) },
            trailingContent = { Icon(painterResource(icon), contentDescription = null) },
            modifier =
                Modifier
                    .padding(horizontal = 8.dp)
                    .clickable(onClickLabel = actionLabel, onClick = onExpand),
        )
    }
    if (!expanded) return
    item(key = "subtitle-language:off") {
        Choice(
            label = stringResource(R.string.player_subtitle_language_none),
            selected = selected == null,
            onClick = { onSelect(null) },
        )
    }
    items(subtitleLanguageChoices(), key = { "subtitle-language:${it.tag}" }) { language ->
        Choice(label = language.label, selected = language.tag == selected, onClick = { onSelect(language.tag) })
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
