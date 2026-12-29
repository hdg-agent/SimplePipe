package com.hdg.simplepipe.feature.player

import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** When the player's controls cover the video. */
@RunWith(RobolectricTestRunner::class)
class ControlsVisibilityTest {
    @get:Rule
    val compose = createComposeRule()

    private val player = FakePlayer()
    private lateinit var controls: ControlsVisibility

    @Before
    fun show() {
        // Only the test moves the time, so that the delay before hiding does not pass by itself.
        compose.mainClock.autoAdvance = false
        compose.setContent { controls = rememberControlsVisibility(rememberPlayerState(player)) }
        advance(SHORT_MS)
    }

    @Test
    fun pausingHidesTheControlsAtOnce() {
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        assertVisible(true)

        change { player.set(Player.STATE_READY, playWhenReady = false) }
        assertVisible(false)
    }

    @Test
    fun aTapWhilePausedShowsTheControlsForAMoment() {
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        change { player.set(Player.STATE_READY, playWhenReady = false) }

        change { controls.toggle() }
        assertVisible(true)

        advance(LONG_MS)
        assertVisible(false)
    }

    @Test
    fun theControlsHideAfterAMomentOfPlayback() {
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        advance(LONG_MS)
        assertVisible(false)
    }

    @Test
    fun theControlsStayWhileTheSeekBarIsDragged() {
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        change { controls.isScrubbing = true }
        advance(LONG_MS)
        assertVisible(true)

        change { controls.isScrubbing = false }
        advance(LONG_MS)
        assertVisible(false)
    }

    @Test
    fun theControlsShowWhenTheVideoEnds() {
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        advance(LONG_MS)
        change { player.set(Player.STATE_ENDED, playWhenReady = true) }
        advance(LONG_MS)
        assertVisible(true)
    }

    @Test
    fun theControlsShowWhenAutoplayIsOffAndTheVideoStopsAtItsEnd() {
        change { player.set(Player.STATE_READY, playWhenReady = true) }
        advance(LONG_MS)
        change {
            player.set(
                Player.STATE_READY,
                playWhenReady = false,
                reason = Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
            )
        }
        advance(LONG_MS)
        assertVisible(true)
    }

    private fun change(block: () -> Unit) {
        compose.runOnUiThread(block)
        advance(SHORT_MS)
    }

    private fun advance(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun assertVisible(expected: Boolean) {
        compose.runOnUiThread { assertEquals(expected, controls.isVisible) }
    }

    @OptIn(UnstableApi::class)
    private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private var state = stateOf(STATE_IDLE, playWhenReady = false)

        override fun getState(): State = state

        fun set(
            playbackState: Int,
            playWhenReady: Boolean,
            reason: Int = PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        ) {
            state = stateOf(playbackState, playWhenReady, reason)
            invalidateState()
        }

        private fun stateOf(
            playbackState: Int,
            playWhenReady: Boolean,
            reason: Int = PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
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
                .setPlayWhenReady(playWhenReady, reason)
                .build()
    }

    private companion object {
        const val SHORT_MS = 200L
        const val LONG_MS = 4_000L
    }
}
