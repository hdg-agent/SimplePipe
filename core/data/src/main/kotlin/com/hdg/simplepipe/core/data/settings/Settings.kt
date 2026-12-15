package com.hdg.simplepipe.core.data.settings

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** The user's settings, with SimplePipe's defaults. */
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Wallpaper-based colors on Android 12+; off by default for the brand's red. */
    val dynamicColor: Boolean = false,
    /** How far back the feed goes, in days. */
    val feedHorizonDays: Int = 180,
    val feedRefreshInterval: RefreshInterval = RefreshInterval.SIX_HOURS,
    /** Background feed refreshes only on Wi-Fi or other unmetered networks. */
    val feedRefreshUnmeteredOnly: Boolean = false,
    /** YouTube Shorts are listed in the feed. */
    val feedShowShorts: Boolean = true,
    /** Highest video height on metered networks (mobile data), or null for no limit. */
    val maxVideoHeightMetered: Int? = 720,
    /** Highest video height on unmetered networks, or null for no limit. */
    val maxVideoHeightUnmetered: Int? = null,
    /** Audio keeps playing when the app goes to the background; otherwise playback pauses. */
    val backgroundPlayback: Boolean = true,
    /** Leaving the app while a video plays shrinks it to picture-in-picture. */
    val autoPictureInPicture: Boolean = true,
    /**
     * Subtitles shown automatically, as an IETF BCP 47 language tag (e.g. `fr`), or null for
     * none. A video without subtitles in that language gets YouTube's translation into it.
     */
    val subtitleLanguage: String? = null,
    /** Videos start where they were left. */
    val resumePlayback: Boolean = true,
    val recordWatchHistory: Boolean = true,
    val rememberSearches: Boolean = true,
) {
    companion object {
        val FEED_HORIZON_CHOICES = listOf(30, 90, 180, 365)
        val VIDEO_HEIGHT_CHOICES = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144)

        /** Languages offered for subtitles: the most common ones on YouTube; the device's is added. */
        val SUBTITLE_LANGUAGE_CHOICES =
            listOf(
                "ar",
                "bn",
                "de",
                "en",
                "es",
                "fa",
                "fr",
                "hi",
                "id",
                "it",
                "ja",
                "ko",
                "nl",
                "pl",
                "pt",
                "ru",
                "sv",
                "th",
                "tr",
                "uk",
                "vi",
                "zh-Hans",
                "zh-Hant",
            )
    }
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** Background feed refresh period; [OFF] refreshes only on demand. */
enum class RefreshInterval(
    val duration: Duration?,
) {
    OFF(null),
    THREE_HOURS(3.hours),
    SIX_HOURS(6.hours),
    TWELVE_HOURS(12.hours),
    DAILY(24.hours),
}
