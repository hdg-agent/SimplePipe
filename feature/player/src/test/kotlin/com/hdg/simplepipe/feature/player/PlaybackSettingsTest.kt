package com.hdg.simplepipe.feature.player

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.core.player.videoHeight
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The player's settings: each row shows its current value and opens a drop-down list. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class PlaybackSettingsTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val player = RecordingPlayer()
    private var chosenAutoplay: Boolean? = null

    @Test
    fun theQualityIsChosenInADropDownList() {
        show()
        // The row shows the quality being played; the list is closed.
        compose.onNode(hasText(string(R.string.player_quality)) and hasRole(Role.DropdownList)).performClick()

        val auto = context.getString(R.string.player_quality_auto_current, "1080p")
        compose.onNode(hasText(auto) and hasRole(Role.RadioButton)).assertIsSelected()
        compose.onNode(hasText("480p") and hasRole(Role.RadioButton)).performClick()

        assertEquals(480, player.chosenParameters?.videoHeight())
        compose.onNodeWithText("480p").assertDoesNotExist()
    }

    @Test
    fun theSpeedIsChosenInADropDownList() {
        show()
        compose.onNode(hasText(string(R.string.player_speed)) and hasRole(Role.DropdownList)).performClick()

        val normal = hasText(string(R.string.player_speed_normal)) and hasRole(Role.RadioButton)
        compose.onNode(normal).assertIsSelected()
        compose.onNode(hasText("2×") and hasRole(Role.RadioButton)).performClick()

        assertEquals(2f, player.chosenSpeed)
    }

    @Test
    fun autoplayIsASwitch() {
        show()
        val row = hasText(string(R.string.player_autoplay_next)) and hasRole(Role.Switch)
        compose
            .onNode(row)
            .performScrollTo()
            .assertIsOn()
            .performClick()

        assertEquals(false, chosenAutoplay)
    }

    private fun show() {
        compose.setContent {
            SimplePipeTheme {
                PlaybackSettings(
                    state = rememberPlayerState(player),
                    subtitleLanguage = null,
                    onSubtitleLanguage = {},
                    autoplayNext = true,
                    onAutoplayNext = { chosenAutoplay = it },
                )
            }
        }
    }

    private fun string(id: Int) = context.getString(id)

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    /** Plays a video in 1080p that also exists in 480p, and records what is asked. */
    private class RecordingPlayer : ForwardingPlayer(VideoPlayer()) {
        var chosenParameters: TrackSelectionParameters? = null
        var chosenSpeed: Float? = null

        override fun setTrackSelectionParameters(parameters: TrackSelectionParameters) {
            chosenParameters = parameters
        }

        override fun setPlaybackSpeed(speed: Float) {
            chosenSpeed = speed
        }
    }

    private class VideoPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private val qualities =
            Tracks.Group(
                TrackGroup(format(1080), format(480)),
                true,
                intArrayOf(C.FORMAT_HANDLED, C.FORMAT_HANDLED),
                booleanArrayOf(true, false),
            )

        override fun getState(): State =
            State
                .Builder()
                .setAvailableCommands(
                    Player.Commands
                        .Builder()
                        .addAllCommands()
                        .build(),
                ).setPlaylist(listOf(MediaItemData.Builder("video").setTracks(Tracks(listOf(qualities))).build()))
                .setPlaybackState(STATE_READY)
                .build()

        private fun format(height: Int): Format =
            Format
                .Builder()
                .setId("$height")
                .setSampleMimeType("video/avc")
                .setWidth(height * 16 / 9)
                .setHeight(height)
                .build()
    }
}
