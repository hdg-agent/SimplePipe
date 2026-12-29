package com.hdg.simplepipe.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * The user's settings, stored with Preferences DataStore. Unknown or invalid stored values
 * fall back to the defaults of [Settings], so that removing a choice never breaks reading.
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<Settings> =
        dataStore.data
            .catch { exception ->
                // A corrupted or unreadable file must not prevent the app from starting.
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }.map { it.toSettings() }
            .distinctUntilChanged()

    suspend fun current(): Settings = settings.first()

    suspend fun setTheme(theme: ThemeMode) = set { it[THEME] = theme.name }

    suspend fun setDynamicColor(enabled: Boolean) = set { it[DYNAMIC_COLOR] = enabled }

    suspend fun setFeedHorizonDays(days: Int) {
        require(days > 0) { "The feed horizon must be positive, got $days" }
        set { it[FEED_HORIZON_DAYS] = days }
    }

    suspend fun setFeedRefreshInterval(interval: RefreshInterval) = set { it[FEED_REFRESH_INTERVAL] = interval.name }

    suspend fun setFeedRefreshUnmeteredOnly(enabled: Boolean) = set { it[FEED_REFRESH_UNMETERED_ONLY] = enabled }

    suspend fun setFeedShowShorts(enabled: Boolean) = set { it[FEED_SHOW_SHORTS] = enabled }

    suspend fun setMaxVideoHeight(
        metered: Boolean,
        height: Int?,
    ) = set { preferences ->
        val key = if (metered) MAX_HEIGHT_METERED else MAX_HEIGHT_UNMETERED
        // 0 stores "no limit", distinct from "never set" which means the default.
        preferences[key] = height ?: NO_LIMIT
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        require(speed > 0f) { "The playback speed must be positive, got $speed" }
        set { it[PLAYBACK_SPEED] = speed }
    }

    /** Fixes the video height for the next videos, or lets the player adapt when null. */
    suspend fun setVideoHeight(height: Int?) =
        set { preferences ->
            if (height == null) preferences.remove(VIDEO_HEIGHT) else preferences[VIDEO_HEIGHT] = height
        }

    /** The highest quality to download, or null for the best one. */
    suspend fun setDownloadHeight(height: Int?) = set { it[DOWNLOAD_HEIGHT] = height ?: NO_LIMIT }

    suspend fun setAmbientMode(enabled: Boolean) = set { it[AMBIENT_MODE] = enabled }

    suspend fun setAutoplayNext(enabled: Boolean) = set { it[AUTOPLAY_NEXT] = enabled }

    suspend fun setBackgroundPlayback(enabled: Boolean) = set { it[BACKGROUND_PLAYBACK] = enabled }

    suspend fun setAutoPictureInPicture(enabled: Boolean) = set { it[AUTO_PICTURE_IN_PICTURE] = enabled }

    /** Shows subtitles in [languageTag] automatically, or none when null. */
    suspend fun setSubtitleLanguage(languageTag: String?) =
        set { preferences ->
            if (languageTag.isNullOrBlank()) {
                preferences.remove(SUBTITLE_LANGUAGE)
            } else {
                preferences[SUBTITLE_LANGUAGE] =
                    languageTag
            }
        }

    suspend fun setResumePlayback(enabled: Boolean) = set { it[RESUME_PLAYBACK] = enabled }

    suspend fun setRecordWatchHistory(enabled: Boolean) = set { it[RECORD_WATCH_HISTORY] = enabled }

    suspend fun setRememberSearches(enabled: Boolean) = set { it[REMEMBER_SEARCHES] = enabled }

    private suspend fun set(change: (MutablePreferences) -> Unit) {
        dataStore.edit(change)
    }

    private fun Preferences.toSettings(): Settings {
        val defaults = Settings()
        return Settings(
            theme = enumOrDefault(this[THEME], defaults.theme),
            dynamicColor = this[DYNAMIC_COLOR] ?: defaults.dynamicColor,
            feedHorizonDays = this[FEED_HORIZON_DAYS]?.takeIf { it > 0 } ?: defaults.feedHorizonDays,
            feedRefreshInterval = enumOrDefault(this[FEED_REFRESH_INTERVAL], defaults.feedRefreshInterval),
            feedRefreshUnmeteredOnly = this[FEED_REFRESH_UNMETERED_ONLY] ?: defaults.feedRefreshUnmeteredOnly,
            feedShowShorts = this[FEED_SHOW_SHORTS] ?: defaults.feedShowShorts,
            maxVideoHeightMetered = heightOrDefault(this[MAX_HEIGHT_METERED], defaults.maxVideoHeightMetered),
            maxVideoHeightUnmetered = heightOrDefault(this[MAX_HEIGHT_UNMETERED], defaults.maxVideoHeightUnmetered),
            playbackSpeed = this[PLAYBACK_SPEED]?.takeIf { it > 0f } ?: defaults.playbackSpeed,
            videoHeight = this[VIDEO_HEIGHT]?.takeIf { it > 0 } ?: defaults.videoHeight,
            downloadHeight = heightOrDefault(this[DOWNLOAD_HEIGHT], defaults.downloadHeight),
            ambientMode = this[AMBIENT_MODE] ?: defaults.ambientMode,
            autoplayNext = this[AUTOPLAY_NEXT] ?: defaults.autoplayNext,
            backgroundPlayback = this[BACKGROUND_PLAYBACK] ?: defaults.backgroundPlayback,
            autoPictureInPicture = this[AUTO_PICTURE_IN_PICTURE] ?: defaults.autoPictureInPicture,
            subtitleLanguage = this[SUBTITLE_LANGUAGE]?.takeIf(String::isNotBlank) ?: defaults.subtitleLanguage,
            resumePlayback = this[RESUME_PLAYBACK] ?: defaults.resumePlayback,
            recordWatchHistory = this[RECORD_WATCH_HISTORY] ?: defaults.recordWatchHistory,
            rememberSearches = this[REMEMBER_SEARCHES] ?: defaults.rememberSearches,
        )
    }

    private inline fun <reified E : Enum<E>> enumOrDefault(
        name: String?,
        default: E,
    ): E = enumValues<E>().firstOrNull { it.name == name } ?: default

    private fun heightOrDefault(
        stored: Int?,
        default: Int?,
    ): Int? =
        when {
            stored == null -> default
            stored == NO_LIMIT -> null
            stored > 0 -> stored
            else -> default
        }

    private companion object {
        const val NO_LIMIT = 0
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val FEED_HORIZON_DAYS = intPreferencesKey("feed_horizon_days")
        val FEED_REFRESH_INTERVAL = stringPreferencesKey("feed_refresh_interval")
        val FEED_REFRESH_UNMETERED_ONLY = booleanPreferencesKey("feed_refresh_unmetered_only")
        val FEED_SHOW_SHORTS = booleanPreferencesKey("feed_show_shorts")
        val MAX_HEIGHT_METERED = intPreferencesKey("max_video_height_metered")
        val MAX_HEIGHT_UNMETERED = intPreferencesKey("max_video_height_unmetered")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val VIDEO_HEIGHT = intPreferencesKey("video_height")
        val DOWNLOAD_HEIGHT = intPreferencesKey("download_height")
        val AMBIENT_MODE = booleanPreferencesKey("ambient_mode")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
        val AUTO_PICTURE_IN_PICTURE = booleanPreferencesKey("auto_picture_in_picture")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("subtitle_language")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val RECORD_WATCH_HISTORY = booleanPreferencesKey("record_watch_history")
        val REMEMBER_SEARCHES = booleanPreferencesKey("remember_searches")
    }
}
