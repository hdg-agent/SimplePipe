package com.hdg.simplepipe.core.backup

import com.hdg.simplepipe.core.backup.NewPipeSettings.LeaveAction
import com.hdg.simplepipe.core.backup.NewPipeSettings.Theme
import com.hdg.simplepipe.core.backup.NewPipeSettings.VideoHeightLimit
import com.hdg.simplepipe.core.backup.newpipe.NewPipePreferencesJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewPipePreferencesJsonTest {
    @Test
    fun mapsTheSettingsSimplePipeHas() {
        val settings =
            read(
                """
                {
                  "theme": "black_theme",
                  "default_resolution": "1080p60",
                  "limit_mobile_data_usage": "480p",
                  "enable_watch_history": false,
                  "enable_search_history": true,
                  "enable_playback_resume": false,
                  "minimize_on_exit_key": "minimize_on_exit_popup_key",
                  "main_tabs_position": true,
                  "content_country": "FR",
                  "channel_tabs": ["show_channel_tabs_videos"]
                }
                """,
            )

        assertEquals(
            NewPipeSettings(
                theme = Theme.DARK,
                maxVideoHeight = VideoHeightLimit.Max(1080),
                maxVideoHeightOnMobileData = VideoHeightLimit.Max(480),
                watchHistory = false,
                searchHistory = true,
                resumePlayback = false,
                onLeavePlayer = LeaveAction.PICTURE_IN_PICTURE,
            ),
            settings,
        )
    }

    @Test
    fun readsNoLimitAndEveryTheme() {
        assertEquals(
            NewPipeSettings(
                theme = Theme.SYSTEM,
                maxVideoHeight = VideoHeightLimit.None,
                maxVideoHeightOnMobileData = VideoHeightLimit.None,
                onLeavePlayer = LeaveAction.STOP,
            ),
            read(
                """{"theme":"auto_device_theme","default_resolution":"best_resolution",
                "limit_mobile_data_usage":"limit_data_usage_none","minimize_on_exit_key":"minimize_on_exit_none_key"}""",
            ),
        )
        assertEquals(Theme.LIGHT, read("""{"theme":"light_theme"}""").theme)
    }

    @Test
    fun ignoresWhatItDoesNotUnderstand() {
        assertEquals(
            NewPipeSettings(),
            read(
                """{"theme":"pink_theme","default_resolution":"8K","enable_watch_history":"no",
                "minimize_on_exit_key":42}""",
            ),
        )
        assertTrue(read("not json").isEmpty)
        assertTrue(read("[1, 2]").isEmpty)
    }

    private fun read(json: String) = NewPipePreferencesJson.read(json.trimIndent().toByteArray())
}
