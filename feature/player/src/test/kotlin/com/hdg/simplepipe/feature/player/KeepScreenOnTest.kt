package com.hdg.simplepipe.feature.player

import android.os.Looper
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The screen stays on only while a video plays or loads. */
@RunWith(RobolectricTestRunner::class)
class KeepScreenOnTest {
    @get:Rule
    val compose = createComposeRule()

    private val player = FakePlayer()
    private var shown by mutableStateOf(true)
    private lateinit var view: View

    @Test
    fun theScreenStaysOnWhilePlayingAndLoading() {
        show()
        assertKeepsScreenOn(false)

        change { player.set(Player.STATE_BUFFERING, playWhenReady = true) }
        assertKeepsScreenOn(true)

        change { player.set(Player.STATE_READY, playWhenReady = true) }
        assertKeepsScreenOn(true)
    }

    @Test
    fun aPausedOrEndedVideoLetsTheScreenTurnOff() {
        show()
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        change { player.set(Player.STATE_READY, playWhenReady = false) }
        assertKeepsScreenOn(false)

        change { player.set(Player.STATE_READY, playWhenReady = true) }
        assertKeepsScreenOn(true)

        change { player.set(Player.STATE_ENDED, playWhenReady = true) }
        assertKeepsScreenOn(false)
    }

    @Test
    fun leavingThePlayerLetsTheScreenTurnOff() {
        show()
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        change { shown = false }
        assertKeepsScreenOn(false)
    }

    private fun show() {
        compose.setContent {
            view = LocalView.current
            val state = rememberPlayerState(player)
            if (shown) Box(Modifier.keepScreenOnDuringPlayback(state))
        }
        compose.waitForIdle()
    }

    private fun change(block: () -> Unit) {
        compose.runOnIdle(block)
        compose.waitForIdle()
    }

    private fun assertKeepsScreenOn(expected: Boolean) {
        compose.runOnIdle { assertEquals(expected, view.keepScreenOn) }
    }

    @OptIn(UnstableApi::class)
    private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private var state = stateOf(STATE_IDLE, playWhenReady = false)

        override fun getState(): State = state

        fun set(
            playbackState: Int,
            playWhenReady: Boolean,
        ) {
            state = stateOf(playbackState, playWhenReady)
            invalidateState()
        }

        private fun stateOf(
            playbackState: Int,
            playWhenReady: Boolean,
        ): State =
            State
                .Builder()
                .setAvailableCommands(
                    Player.Commands
                        .Builder()
                        .addAllCommands()
                        .build(),
                ).setPlaylist(listOf(MediaItemData.Builder("video").build()))
                .setPlaybackState(playbackState)
                .setPlayWhenReady(playWhenReady, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .build()
    }
}
