package com.hdg.simplepipe.feature.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.model.AppVersion
import com.hdg.simplepipe.core.data.settings.RefreshInterval
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.ThemeMode
import com.hdg.simplepipe.core.data.settings.subtitleLanguageChoices
import com.hdg.simplepipe.core.data.settings.subtitleLanguageLabel
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import org.koin.compose.viewmodel.koinViewModel
import java.text.NumberFormat

private const val SOURCE_URL = "https://github.com/hdg-agent/SimplePipe"
private const val NEWPIPE_URL = "https://github.com/TeamNewPipe/NewPipe"

/** The settings screen: appearance, feed, player, privacy and about. */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onOpenYouTubeVerification: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val current = settings ?: return
    SettingsContent(
        settings = current,
        appVersion = viewModel.appVersion,
        actions =
            SettingsActions(
                onTheme = viewModel::setTheme,
                onDynamicColor = viewModel::setDynamicColor,
                onFeedHorizon = viewModel::setFeedHorizonDays,
                onFeedRefreshInterval = viewModel::setFeedRefreshInterval,
                onFeedRefreshUnmeteredOnly = viewModel::setFeedRefreshUnmeteredOnly,
                onFeedShowShorts = viewModel::setFeedShowShorts,
                onSubtitleLanguage = viewModel::setSubtitleLanguage,
                onVideoHeight = viewModel::setVideoHeight,
                onPlaybackSpeed = viewModel::setPlaybackSpeed,
                onAmbientMode = viewModel::setAmbientMode,
                onMaxVideoHeight = viewModel::setMaxVideoHeight,
                onBackgroundPlayback = viewModel::setBackgroundPlayback,
                onAutoPictureInPicture = viewModel::setAutoPictureInPicture,
                onResumePlayback = viewModel::setResumePlayback,
                onRecordWatchHistory = viewModel::setRecordWatchHistory,
                onRememberSearches = viewModel::setRememberSearches,
                onClearWatchHistory = viewModel::clearWatchHistory,
                onClearSearchHistory = viewModel::clearSearchHistory,
                onOpenYouTubeVerification = onOpenYouTubeVerification,
            ),
        modifier = modifier,
    )
}

/** What the settings screen can change; grouped to keep the composables' signatures short. */
internal class SettingsActions(
    val onTheme: (ThemeMode) -> Unit = {},
    val onDynamicColor: (Boolean) -> Unit = {},
    val onFeedHorizon: (Int) -> Unit = {},
    val onFeedRefreshInterval: (RefreshInterval) -> Unit = {},
    val onFeedRefreshUnmeteredOnly: (Boolean) -> Unit = {},
    val onFeedShowShorts: (Boolean) -> Unit = {},
    val onSubtitleLanguage: (String?) -> Unit = {},
    val onVideoHeight: (Int?) -> Unit = {},
    val onPlaybackSpeed: (Float) -> Unit = {},
    val onAmbientMode: (Boolean) -> Unit = {},
    val onMaxVideoHeight: (metered: Boolean, height: Int?) -> Unit = { _, _ -> },
    val onBackgroundPlayback: (Boolean) -> Unit = {},
    val onAutoPictureInPicture: (Boolean) -> Unit = {},
    val onResumePlayback: (Boolean) -> Unit = {},
    val onRecordWatchHistory: (Boolean) -> Unit = {},
    val onRememberSearches: (Boolean) -> Unit = {},
    val onClearWatchHistory: () -> Unit = {},
    val onClearSearchHistory: () -> Unit = {},
    val onOpenYouTubeVerification: () -> Unit = {},
)

/** The dialogs the screen can show, one at a time. */
private enum class SettingsDialog {
    THEME,
    FEED_HORIZON,
    FEED_REFRESH,
    MAX_HEIGHT_METERED,
    MAX_HEIGHT_UNMETERED,
    SUBTITLE_LANGUAGE,
    VIDEO_HEIGHT,
    PLAYBACK_SPEED,
    CLEAR_WATCH_HISTORY,
    CLEAR_SEARCH_HISTORY,
}

@Composable
internal fun SettingsContent(
    settings: Settings,
    appVersion: AppVersion,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val open: (SettingsDialog) -> Unit = { dialog = it }
    LazyColumn(modifier = modifier.fillMaxSize()) {
        appearanceSection(settings, actions, open)
        feedSection(settings, actions, open)
        playerSection(settings, actions, open)
        privacySection(settings, actions, open)
        aboutSection(appVersion)
    }
    dialog?.let { shown ->
        SettingsDialogs(shown, settings, actions, onDismiss = { dialog = null })
    }
}

private fun LazyListScope.appearanceSection(
    settings: Settings,
    actions: SettingsActions,
    open: (SettingsDialog) -> Unit,
) {
    item(key = "appearance") { SectionHeader(R.string.settings_appearance) }
    item(key = "theme") {
        ChoiceRow(
            title = stringResource(R.string.settings_theme),
            value = stringResource(settings.theme.label()),
            onClick = { open(SettingsDialog.THEME) },
        )
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        item(key = "dynamic-color") {
            SwitchRow(
                title = stringResource(R.string.settings_dynamic_color),
                summary = stringResource(R.string.settings_dynamic_color_summary),
                checked = settings.dynamicColor,
                onCheckedChange = actions.onDynamicColor,
            )
        }
    }
}

private fun LazyListScope.feedSection(
    settings: Settings,
    actions: SettingsActions,
    open: (SettingsDialog) -> Unit,
) {
    item(key = "feed") { SectionHeader(R.string.settings_feed) }
    item(key = "feed-horizon") {
        ChoiceRow(
            title = stringResource(R.string.settings_feed_horizon),
            value = daysLabel(settings.feedHorizonDays),
            onClick = { open(SettingsDialog.FEED_HORIZON) },
        )
    }
    item(key = "feed-refresh") {
        ChoiceRow(
            title = stringResource(R.string.settings_feed_refresh),
            value = stringResource(settings.feedRefreshInterval.label()),
            onClick = { open(SettingsDialog.FEED_REFRESH) },
        )
    }
    item(key = "feed-unmetered") {
        SwitchRow(
            title = stringResource(R.string.settings_feed_unmetered_only),
            summary = stringResource(R.string.settings_feed_unmetered_only_summary),
            checked = settings.feedRefreshUnmeteredOnly,
            enabled = settings.feedRefreshInterval != RefreshInterval.OFF,
            onCheckedChange = actions.onFeedRefreshUnmeteredOnly,
        )
    }
    item(key = "feed-shorts") {
        SwitchRow(
            title = stringResource(R.string.settings_feed_show_shorts),
            summary = stringResource(R.string.settings_feed_show_shorts_summary),
            checked = settings.feedShowShorts,
            onCheckedChange = actions.onFeedShowShorts,
        )
    }
}

private fun LazyListScope.playerSection(
    settings: Settings,
    actions: SettingsActions,
    open: (SettingsDialog) -> Unit,
) {
    item(key = "player") { SectionHeader(R.string.settings_player) }
    item(key = "height-metered") {
        ChoiceRow(
            title = stringResource(R.string.settings_max_height_metered),
            value = heightLabel(settings.maxVideoHeightMetered),
            onClick = { open(SettingsDialog.MAX_HEIGHT_METERED) },
        )
    }
    item(key = "height-unmetered") {
        ChoiceRow(
            title = stringResource(R.string.settings_max_height_unmetered),
            value = heightLabel(settings.maxVideoHeightUnmetered),
            onClick = { open(SettingsDialog.MAX_HEIGHT_UNMETERED) },
        )
    }
    item(key = "video-height") {
        ChoiceRow(
            title = stringResource(R.string.settings_video_height),
            value =
                settings.videoHeight?.let { stringResource(R.string.settings_height, it) }
                    ?: stringResource(R.string.settings_video_height_auto),
            onClick = { open(SettingsDialog.VIDEO_HEIGHT) },
        )
    }
    item(key = "playback-speed") {
        ChoiceRow(
            title = stringResource(R.string.settings_playback_speed),
            value = speedLabel(settings.playbackSpeed),
            onClick = { open(SettingsDialog.PLAYBACK_SPEED) },
        )
    }
    item(key = "subtitle-language") {
        ChoiceRow(
            title = stringResource(R.string.settings_subtitle_language),
            value = subtitleLanguageName(settings.subtitleLanguage),
            onClick = { open(SettingsDialog.SUBTITLE_LANGUAGE) },
        )
    }
    item(key = "ambient") {
        SwitchRow(
            title = stringResource(R.string.settings_ambient_mode),
            summary = stringResource(R.string.settings_ambient_mode_summary),
            checked = settings.ambientMode,
            onCheckedChange = actions.onAmbientMode,
        )
    }
    item(key = "background") {
        SwitchRow(
            title = stringResource(R.string.settings_background_playback),
            summary = stringResource(R.string.settings_background_playback_summary),
            checked = settings.backgroundPlayback,
            onCheckedChange = actions.onBackgroundPlayback,
        )
    }
    item(key = "pip") {
        SwitchRow(
            title = stringResource(R.string.settings_auto_pip),
            summary = stringResource(R.string.settings_auto_pip_summary),
            checked = settings.autoPictureInPicture,
            onCheckedChange = actions.onAutoPictureInPicture,
        )
    }
    item(key = "resume") {
        SwitchRow(
            title = stringResource(R.string.settings_resume),
            summary = stringResource(R.string.settings_resume_summary),
            checked = settings.resumePlayback,
            onCheckedChange = actions.onResumePlayback,
        )
    }
}

private fun LazyListScope.privacySection(
    settings: Settings,
    actions: SettingsActions,
    open: (SettingsDialog) -> Unit,
) {
    item(key = "privacy") { SectionHeader(R.string.settings_privacy) }
    item(key = "record-history") {
        SwitchRow(
            title = stringResource(R.string.settings_record_history),
            summary = stringResource(R.string.settings_record_history_summary),
            checked = settings.recordWatchHistory,
            onCheckedChange = actions.onRecordWatchHistory,
        )
    }
    item(key = "remember-searches") {
        SwitchRow(
            title = stringResource(R.string.settings_remember_searches),
            checked = settings.rememberSearches,
            onCheckedChange = actions.onRememberSearches,
        )
    }
    item(key = "clear-history") {
        ActionRow(
            title = stringResource(R.string.settings_clear_history),
            onClick = { open(SettingsDialog.CLEAR_WATCH_HISTORY) },
        )
    }
    item(key = "clear-searches") {
        ActionRow(
            title = stringResource(R.string.settings_clear_searches),
            onClick = { open(SettingsDialog.CLEAR_SEARCH_HISTORY) },
        )
    }
    item(key = "youtube-verification") {
        ActionRow(
            title = stringResource(R.string.settings_youtube_verification),
            summary = stringResource(R.string.settings_youtube_verification_summary),
            onClick = actions.onOpenYouTubeVerification,
        )
    }
}

private fun LazyListScope.aboutSection(appVersion: AppVersion) {
    item(key = "about") { SectionHeader(R.string.settings_about) }
    item(key = "version") {
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_version)) },
            supportingContent = { Text(appVersion.name) },
        )
    }
    item(key = "source") {
        val uriHandler = LocalUriHandler.current
        ActionRow(
            title = stringResource(R.string.settings_source),
            summary = stringResource(R.string.settings_license),
            onClick = { uriHandler.openUri(SOURCE_URL) },
        )
    }
    item(key = "newpipe") {
        val uriHandler = LocalUriHandler.current
        ActionRow(
            title = stringResource(R.string.settings_based_on_newpipe),
            summary = stringResource(R.string.settings_based_on_newpipe_summary),
            onClick = { uriHandler.openUri(NEWPIPE_URL) },
        )
    }
}

@Composable
private fun SettingsDialogs(
    dialog: SettingsDialog,
    settings: Settings,
    actions: SettingsActions,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        SettingsDialog.THEME -> {
            ChoiceDialog(
                title = stringResource(R.string.settings_theme),
                options = ThemeMode.entries,
                selected = settings.theme,
                label = { stringResource(it.label()) },
                onSelect = actions.onTheme,
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.FEED_HORIZON -> {
            ChoiceDialog(
                title = stringResource(R.string.settings_feed_horizon),
                options = (Settings.FEED_HORIZON_CHOICES + settings.feedHorizonDays).distinct().sorted(),
                selected = settings.feedHorizonDays,
                label = { daysLabel(it) },
                onSelect = actions.onFeedHorizon,
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.FEED_REFRESH -> {
            ChoiceDialog(
                title = stringResource(R.string.settings_feed_refresh),
                options = RefreshInterval.entries,
                selected = settings.feedRefreshInterval,
                label = { stringResource(it.label()) },
                onSelect = actions.onFeedRefreshInterval,
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.MAX_HEIGHT_METERED, SettingsDialog.MAX_HEIGHT_UNMETERED -> {
            val metered = dialog == SettingsDialog.MAX_HEIGHT_METERED
            ChoiceDialog(
                title =
                    stringResource(
                        if (metered) R.string.settings_max_height_metered else R.string.settings_max_height_unmetered,
                    ),
                options = listOf<Int?>(null) + Settings.VIDEO_HEIGHT_CHOICES,
                selected = if (metered) settings.maxVideoHeightMetered else settings.maxVideoHeightUnmetered,
                label = { heightLabel(it) },
                onSelect = { actions.onMaxVideoHeight(metered, it) },
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.VIDEO_HEIGHT -> {
            ChoiceDialog(
                title = stringResource(R.string.settings_video_height),
                options = listOf<Int?>(null) + Settings.VIDEO_HEIGHT_CHOICES,
                selected = settings.videoHeight,
                label = { height ->
                    height?.let { stringResource(R.string.settings_height, it) }
                        ?: stringResource(R.string.settings_video_height_auto)
                },
                onSelect = actions.onVideoHeight,
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.PLAYBACK_SPEED -> {
            ChoiceDialog(
                title = stringResource(R.string.settings_playback_speed),
                options = Settings.SPEED_CHOICES,
                selected = settings.playbackSpeed,
                label = { speedLabel(it) },
                onSelect = actions.onPlaybackSpeed,
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.SUBTITLE_LANGUAGE -> {
            ChoiceDialog(
                title = stringResource(R.string.settings_subtitle_language),
                options = listOf<String?>(null) + subtitleLanguageChoices().map { it.tag },
                selected = settings.subtitleLanguage,
                label = { subtitleLanguageName(it) },
                onSelect = actions.onSubtitleLanguage,
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.CLEAR_WATCH_HISTORY -> {
            ConfirmDialog(
                title = stringResource(R.string.settings_clear_history),
                text = stringResource(R.string.settings_clear_history_text),
                onConfirm = actions.onClearWatchHistory,
                onDismiss = onDismiss,
            )
        }

        SettingsDialog.CLEAR_SEARCH_HISTORY -> {
            ConfirmDialog(
                title = stringResource(R.string.settings_clear_searches),
                text = stringResource(R.string.settings_clear_searches_text),
                onConfirm = actions.onClearSearchHistory,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun SectionHeader(title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
                .semantics { heading() },
    )
}

@Composable
private fun ChoiceRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    ActionRow(title = title, summary = value, onClick = onClick)
}

@Composable
private fun ActionRow(
    title: String,
    onClick: () -> Unit,
    summary: String? = null,
) {
    ListItem(
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        headlineContent = { Text(title) },
        supportingContent =
            if (summary != null) {
                { Text(summary) }
            } else {
                null
            },
    )
}

/** The whole row toggles the switch, and is announced as one switch by accessibility services. */
@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    ListItem(
        modifier =
            Modifier.toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        headlineContent = { Text(title) },
        supportingContent =
            if (summary != null) {
                { Text(summary) }
            } else {
                null
            },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
    )
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.selectableGroup()) {
                items(options.size) { index ->
                    val option = options[index]
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = option == selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onSelect(option)
                                        onDismiss()
                                    },
                                ).padding(vertical = 12.dp),
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Text(label(option), modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
            ) { Text(stringResource(R.string.settings_clear)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun speedLabel(speed: Float): String =
    if (speed == 1f) {
        stringResource(R.string.settings_playback_speed_normal)
    } else {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(speed) + "×"
    }

@Composable
private fun subtitleLanguageName(tag: String?): String =
    tag?.let { subtitleLanguageLabel(it) } ?: stringResource(R.string.settings_subtitle_language_none)

@Composable
private fun daysLabel(days: Int): String = pluralStringResource(R.plurals.settings_days, days, days)

@Composable
private fun heightLabel(height: Int?): String =
    if (height == null) stringResource(R.string.settings_no_limit) else stringResource(R.string.settings_height, height)

private fun ThemeMode.label(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

private fun RefreshInterval.label(): Int =
    when (this) {
        RefreshInterval.OFF -> R.string.settings_refresh_off
        RefreshInterval.THREE_HOURS -> R.string.settings_refresh_3h
        RefreshInterval.SIX_HOURS -> R.string.settings_refresh_6h
        RefreshInterval.TWELVE_HOURS -> R.string.settings_refresh_12h
        RefreshInterval.DAILY -> R.string.settings_refresh_daily
    }

@Preview
@Composable
private fun SettingsContentPreview() {
    SimplePipeTheme {
        SettingsContent(
            settings = Settings(),
            appVersion = AppVersion(name = "1.0.0", code = 1),
            actions = SettingsActions(),
        )
    }
}
