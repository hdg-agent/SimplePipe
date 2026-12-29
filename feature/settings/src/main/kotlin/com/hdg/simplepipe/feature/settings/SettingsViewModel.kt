package com.hdg.simplepipe.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.data.HistoryRepository
import com.hdg.simplepipe.core.data.SearchRepository
import com.hdg.simplepipe.core.data.model.AppVersion
import com.hdg.simplepipe.core.data.settings.RefreshInterval
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The settings screen: every change is stored at once, there is nothing to save. */
class SettingsViewModel(
    private val repository: SettingsRepository,
    private val history: HistoryRepository,
    private val search: SearchRepository,
    val appVersion: AppVersion,
) : ViewModel() {
    /** The stored settings, or null until they are read. */
    val settings: StateFlow<Settings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setTheme(theme: ThemeMode) = launch { repository.setTheme(theme) }

    fun setDynamicColor(enabled: Boolean) = launch { repository.setDynamicColor(enabled) }

    fun setFeedHorizonDays(days: Int) = launch { repository.setFeedHorizonDays(days) }

    fun setFeedRefreshInterval(interval: RefreshInterval) = launch { repository.setFeedRefreshInterval(interval) }

    fun setFeedRefreshUnmeteredOnly(enabled: Boolean) = launch { repository.setFeedRefreshUnmeteredOnly(enabled) }

    fun setFeedShowShorts(enabled: Boolean) = launch { repository.setFeedShowShorts(enabled) }

    fun setSubtitleLanguage(language: String?) = launch { repository.setSubtitleLanguage(language) }

    fun setVideoHeight(height: Int?) = launch { repository.setVideoHeight(height) }

    fun setPlaybackSpeed(speed: Float) = launch { repository.setPlaybackSpeed(speed) }

    fun setDownloadHeight(height: Int?) = launch { repository.setDownloadHeight(height) }

    fun setAutoplayNext(enabled: Boolean) = launch { repository.setAutoplayNext(enabled) }

    fun setAmbientMode(enabled: Boolean) = launch { repository.setAmbientMode(enabled) }

    fun setMaxVideoHeight(
        metered: Boolean,
        height: Int?,
    ) = launch { repository.setMaxVideoHeight(metered, height) }

    fun setBackgroundPlayback(enabled: Boolean) = launch { repository.setBackgroundPlayback(enabled) }

    fun setAutoPictureInPicture(enabled: Boolean) = launch { repository.setAutoPictureInPicture(enabled) }

    fun setResumePlayback(enabled: Boolean) = launch { repository.setResumePlayback(enabled) }

    fun setRecordWatchHistory(enabled: Boolean) = launch { repository.setRecordWatchHistory(enabled) }

    fun setRememberSearches(enabled: Boolean) = launch { repository.setRememberSearches(enabled) }

    fun clearWatchHistory() = launch { history.clear() }

    fun clearSearchHistory() = launch { search.clearHistory() }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
