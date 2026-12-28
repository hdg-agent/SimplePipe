package com.hdg.simplepipe.feature.player

import android.util.Rational
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Android refuses more than 60 picture-in-picture ratio changes per minute, by an exception. */
@RunWith(RobolectricTestRunner::class)
class PictureInPictureTest {
    @get:Rule
    val compose = createComposeRule()

    private val updates = mutableListOf<Pair<Boolean, Rational?>>()
    private var playing by mutableStateOf(true)
    private var ratio by mutableStateOf(FOUR_THIRDS)
    private var shown by mutableStateOf(true)

    @Test
    fun pausingAndSeekingKeepTheRatio() {
        show()
        repeat(3) {
            change { playing = false }
            change { playing = true }
        }

        assertEquals(listOf(true, false, true, false, true, false, true), updates.map { it.first })
        assertEquals(setOf<Rational?>(FOUR_THIRDS), updates.map { it.second }.toSet())
    }

    @Test
    fun anotherVideoChangesTheRatioOnce() {
        show()
        change { ratio = WIDE }

        assertEquals(listOf(true to FOUR_THIRDS, true to WIDE), updates)
    }

    @Test
    fun leavingThePlayerTurnsAutoEnterOffAndKeepsTheRatio() {
        show()
        change { shown = false }

        assertEquals(listOf(true to FOUR_THIRDS, false to null), updates)
    }

    @Test
    fun theQualitiesOfAVideoShareOneRatio() {
        val sizes = listOf(1920 to 1080, 1280 to 720, 854 to 480, 640 to 360, 426 to 240, 256 to 144)

        assertEquals(1, sizes.map { (width, height) -> rational(width, height) }.toSet().size)
        assertEquals(1, sizes.map { (width, height) -> rational(height, width) }.toSet().size)
    }

    @Test
    fun ratiosStayWithinWhatAndroidAccepts() {
        assertEquals(2.38f, rational(4000, 1000)!!.toFloat(), 0.001f)
        assertEquals(2.38f, rational(2390, 1000)!!.toFloat(), 0.001f)
        assertEquals(0.42f, rational(1000, 4000)!!.toFloat(), 0.001f)
        assertNull((null as Float?).toPictureInPictureRational())
    }

    private fun show() {
        compose.setContent {
            if (shown) {
                PictureInPictureParamsEffect(playing, ratio) { autoEnter, ratio -> updates += autoEnter to ratio }
            }
        }
        compose.waitForIdle()
    }

    private fun change(block: () -> Unit) {
        compose.runOnIdle(block)
        compose.waitForIdle()
    }

    private fun rational(
        width: Int,
        height: Int,
    ): Rational? = (width.toFloat() / height).toPictureInPictureRational()

    private companion object {
        val FOUR_THIRDS = Rational(4, 3)
        val WIDE = Rational(2, 1)
    }
}
