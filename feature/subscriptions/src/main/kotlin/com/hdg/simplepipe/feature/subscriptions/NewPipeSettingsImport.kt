package com.hdg.simplepipe.feature.subscriptions

import com.hdg.simplepipe.core.backup.NewPipeSettings
import com.hdg.simplepipe.core.backup.NewPipeSettings.LeaveAction
import com.hdg.simplepipe.core.backup.NewPipeSettings.Theme
import com.hdg.simplepipe.core.backup.NewPipeSettings.VideoHeightLimit
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.settings.ThemeMode

/**
 * Applies the settings of a NewPipe backup. Settings the backup does not hold stay as they are.
 * NewPipe's "minimize on app switch" maps to background playback and picture-in-picture: the
 * popup player becomes picture-in-picture, "none" stops playback when leaving the app.
 */
internal suspend fun SettingsRepository.apply(settings: NewPipeSettings) {
    settings.theme?.let { setTheme(it.toThemeMode()) }
    settings.maxVideoHeight?.let { setMaxVideoHeight(metered = false, height = it.toHeight()) }
    settings.maxVideoHeightOnMobileData?.let { setMaxVideoHeight(metered = true, height = it.toHeight()) }
    settings.watchHistory?.let { setRecordWatchHistory(it) }
    settings.searchHistory?.let { setRememberSearches(it) }
    settings.resumePlayback?.let { setResumePlayback(it) }
    when (settings.onLeavePlayer) {
        LeaveAction.STOP -> {
            setBackgroundPlayback(false)
            setAutoPictureInPicture(false)
        }

        LeaveAction.BACKGROUND -> {
            setBackgroundPlayback(true)
            setAutoPictureInPicture(false)
        }

        LeaveAction.PICTURE_IN_PICTURE -> {
            setBackgroundPlayback(true)
            setAutoPictureInPicture(true)
        }

        null -> {
            Unit
        }
    }
}

private fun Theme.toThemeMode(): ThemeMode =
    when (this) {
        Theme.SYSTEM -> ThemeMode.SYSTEM
        Theme.LIGHT -> ThemeMode.LIGHT
        Theme.DARK -> ThemeMode.DARK
    }

/** The highest SimplePipe choice that does not exceed NewPipe's limit; null for no limit. */
private fun VideoHeightLimit.toHeight(): Int? =
    when (this) {
        VideoHeightLimit.None -> {
            null
        }

        is VideoHeightLimit.Max -> {
            Settings.VIDEO_HEIGHT_CHOICES.firstOrNull { it <= height }
                ?: Settings.VIDEO_HEIGHT_CHOICES.last()
        }
    }
