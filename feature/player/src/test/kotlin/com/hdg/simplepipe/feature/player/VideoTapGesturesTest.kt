package com.hdg.simplepipe.feature.player

import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Holding the right half of the video starts something that always ends. */
@RunWith(RobolectricTestRunner::class)
class VideoTapGesturesTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private var shown by mutableStateOf(true)

    @Test
    fun holdingTheRightHalfLastsUntilTheFingerLifts() {
        show()
        press(RIGHT)
        assertEvents("start")

        compose.onNodeWithTag(VIDEO).performTouchInput { up() }
        assertEvents("start", "end")
    }

    @Test
    fun holdingTheLeftHalfDoesNothing() {
        show()
        press(LEFT)
        compose.onNodeWithTag(VIDEO).performTouchInput { up() }
        assertEvents()
    }

    @Test
    fun aTapDoesNotStartAHold() {
        show()
        compose.onNodeWithTag(VIDEO).performTouchInput {
            down(percentOffset(RIGHT, 0.5f))
            up()
        }
        compose.mainClock.advanceTimeBy(HOLD_MS)
        assertEvents("tap")
    }

    @Test
    fun theHoldEndsWhenTheVideoLeavesTheScreen() {
        show()
        press(RIGHT)
        shown = false
        assertEvents("start", "end")
    }

    private fun show() {
        val player = IdlePlayer()
        compose.setContent {
            if (shown) {
                Box(
                    Modifier.size(200.dp, 100.dp).testTag(VIDEO).videoTapGestures(
                        player = player,
                        canSeek = true,
                        feedback = rememberSeekFeedback(),
                        onHoldStart = { events += "start" },
                        onHoldEnd = { events += "end" },
                        onTap = { events += "tap" },
                    ),
                )
            }
        }
    }

    private fun press(x: Float) {
        compose.onNodeWithTag(VIDEO).performTouchInput { down(percentOffset(x, 0.5f)) }
        compose.mainClock.advanceTimeBy(HOLD_MS)
    }

    private fun assertEvents(vararg expected: String) {
        compose.runOnIdle { assertEquals(expected.toList(), events) }
    }

    @OptIn(UnstableApi::class)
    private class IdlePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): State = State.Builder().build()
    }

    private companion object {
        const val VIDEO = "video"
        const val LEFT = 0.25f
        const val RIGHT = 0.75f
        const val HOLD_MS = 1_000L
    }
}
