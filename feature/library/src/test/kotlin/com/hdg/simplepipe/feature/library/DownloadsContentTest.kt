package com.hdg.simplepipe.feature.library

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.model.Download
import com.hdg.simplepipe.core.data.model.DownloadError
import com.hdg.simplepipe.core.data.model.DownloadState
import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.VideoPlayback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.hdg.simplepipe.core.ui.R as UiR

/** The downloads screen on Robolectric: playing, deleting after a confirmation, and retrying. */
@RunWith(RobolectricTestRunner::class)
class DownloadsContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var played: String? = null
    private var retried: Long? = null
    private var deleted: Long? = null

    @Test
    fun withoutDownloadsItSaysHowToAddOne() {
        show()

        compose.onNodeWithText(context.getString(R.string.library_downloads_empty)).assertExists()
    }

    @Test
    fun aDownloadedVideoPlays() {
        show(download(id = 7))

        compose.onNodeWithText("Video 7").performClick()

        assertEquals("https://www.youtube.com/watch?v=7", played)
    }

    @Test
    fun deletingAsksForAConfirmation() {
        show(download(id = 7))

        compose.onNodeWithContentDescription(context.getString(R.string.library_delete_download)).performClick()
        assertNull(deleted)
        compose.onNodeWithText(context.getString(R.string.library_delete)).performClick()

        assertEquals(7L, deleted)
    }

    @Test
    fun aFailedDownloadSaysWhyAndCanBeRetried() {
        show(download(id = 7, state = DownloadState.FAILED, error = DownloadError.STORAGE))

        compose.onNodeWithText(context.getString(R.string.library_download_error_storage)).assertExists()
        compose.onNodeWithText(context.getString(UiR.string.ui_retry)).performClick()

        assertEquals(7L, retried)
    }

    private fun show(vararg downloads: Download) {
        compose.setContent {
            CompositionLocalProvider(LocalVideoPlayback provides playback) {
                SimplePipeTheme {
                    DownloadsContent(
                        downloads = downloads.toList(),
                        onRetry = { retried = it },
                        onDelete = { deleted = it },
                    )
                }
            }
        }
    }

    private val playback =
        object : VideoPlayback {
            override fun play(
                queue: List<VideoItem>,
                startIndex: Int,
                startPositionMs: Long?,
            ) {
                played = queue[startIndex].url
            }

            override fun playNext(video: VideoItem) = Unit

            override fun enqueue(video: VideoItem) = Unit
        }

    private fun download(
        id: Long,
        state: DownloadState = DownloadState.COMPLETED,
        error: DownloadError? = null,
    ) = Download(
        video =
            VideoEntry(
                videoId = id,
                url = "https://www.youtube.com/watch?v=$id",
                title = "Video $id",
                durationSeconds = 60,
                uploaderName = "Channel",
                uploaderUrl = null,
                thumbnailUrl = null,
                viewCount = null,
                uploadDate = null,
                isUploadDateApproximation = false,
                isShort = false,
                isLive = false,
                isMembersOnly = false,
                watched = false,
                positionMs = 0,
            ),
        state = state,
        downloadedBytes = 1_000_000,
        totalBytes = 1_000_000,
        height = 720,
        error = error,
    )
}
