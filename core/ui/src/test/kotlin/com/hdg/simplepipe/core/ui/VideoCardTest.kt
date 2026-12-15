package com.hdg.simplepipe.core.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What TalkBack hears for a video row: its state and the action of a tap. */
@RunWith(RobolectricTestRunner::class)
class VideoCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun aWatchedVideoSaysSo() {
        show(previewVideo(watched = true))

        compose.onNodeWithText(TITLE).assert(hasStateDescription(context.getString(R.string.ui_state_watched)))
    }

    @Test
    fun aStartedVideoSaysHowFar() {
        // 300 s of 754 s.
        show(previewVideo(watched = false))

        compose.onNodeWithText(TITLE).assert(hasStateDescription(context.getString(R.string.ui_state_progress, 39)))
    }

    @Test
    fun aTapPlaysTheVideoAndSaysSo() {
        var clicks = 0
        show(previewVideo(), onClick = { clicks++ })

        compose
            .onNodeWithText(TITLE)
            .assert(
                SemanticsMatcher("onClick label is Play") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == context.getString(R.string.ui_play)
                },
            ).performClick()
        assertEquals(1, clicks)
    }

    private fun show(
        video: VideoCardData,
        // A clickable row merges its texts and state into one node, as TalkBack reads it.
        onClick: () -> Unit = {},
    ) {
        compose.setContent { SimplePipeTheme { VideoCard(video = video, onClick = onClick) } }
    }

    private fun hasStateDescription(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    private companion object {
        const val TITLE = "A video title that is long enough to wrap on two lines in the list"
    }
}
