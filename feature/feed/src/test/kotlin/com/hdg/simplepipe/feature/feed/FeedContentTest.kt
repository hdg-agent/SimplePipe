package com.hdg.simplepipe.feature.feed

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.model.DownloadState
import com.hdg.simplepipe.core.data.model.FeedFilter
import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.data.model.WatchedFilter
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.ui.LocalVideoDownloads
import com.hdg.simplepipe.core.ui.VideoDownloads
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.hdg.simplepipe.core.ui.R as UiR

/** The feed on Robolectric: empty states, the watched toggle, swiping to download and the watched filter in the top bar. */
@RunWith(RobolectricTestRunner::class)
class FeedContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var openedSubscriptions = 0
    private var watchedFilter: WatchedFilter? = null
    private var watchedChange: Pair<Long, Boolean>? = null
    private val downloads = FakeDownloads()

    @Test
    fun withoutSubscriptionsItLeadsToThem() {
        show(FeedUiState(hasSubscriptions = false, isLoading = false))

        compose.onNodeWithText(string(R.string.feed_no_subscriptions)).assertExists()
        compose.onNodeWithText(string(R.string.feed_open_subscriptions)).performClick()

        assertEquals(1, openedSubscriptions)
    }

    @Test
    fun anEmptyUnwatchedFeedSaysTheUserIsCaughtUp() {
        show(FeedUiState(isLoading = false))

        compose.onNodeWithText(string(R.string.feed_empty_unwatched)).assertExists()
    }

    @Test
    fun videosCanBeMarkedWatched() {
        show(FeedUiState(entries = listOf(entry(id = 7)), isLoading = false))

        compose.onNodeWithText("Video 7").assertExists()
        compose.onNodeWithContentDescription(context.getString(UiR.string.ui_mark_watched)).performClick()
        assertEquals(7L to true, watchedChange)
    }

    @Test
    fun theEyeChangesTheWatchedFilter() {
        compose.setContent {
            SimplePipeTheme {
                WatchedFilterButton(selected = WatchedFilter.UNWATCHED, onSelect = { watchedFilter = it })
            }
        }
        val unwatched = string(R.string.feed_filter_unwatched)

        compose.onNodeWithContentDescription(context.getString(R.string.feed_filter_menu, unwatched)).performClick()
        compose.onNodeWithText(string(R.string.feed_filter_all)).performClick()

        assertEquals(WatchedFilter.ALL, watchedFilter)
    }

    @Test
    fun swipingAVideoToEitherSideDownloadsIt() {
        show(FeedUiState(entries = listOf(entry(id = 7), entry(id = 8)), isLoading = false))

        swipeVideo(7) { swipeRight() }
        swipeVideo(8) { swipeLeft() }

        assertEquals(listOf(entry(7).url, entry(8).url), downloads.requested)
    }

    @Test
    fun aShortSwipeDownloadsNothing() {
        show(FeedUiState(entries = listOf(entry(id = 7)), isLoading = false))

        swipeVideo(7) { swipe(start = center, end = center + Offset(60.dp.toPx(), 0f)) }

        assertEquals(emptyList<String>(), downloads.requested)
    }

    @Test
    fun swipingADownloadedVideoDoesNotDownloadItAgain() {
        downloads.state = DownloadState.COMPLETED
        show(FeedUiState(entries = listOf(entry(id = 7)), isLoading = false))

        swipeVideo(7) { swipeRight() }

        assertEquals(emptyList<String>(), downloads.requested)
    }

    @Test
    fun aLiveVideoCannotBeSwiped() {
        show(FeedUiState(entries = listOf(entry(id = 7).copy(isLive = true)), isLoading = false))

        swipeVideo(7) { swipeRight() }

        assertEquals(emptyList<String>(), downloads.requested)
    }

    private fun swipeVideo(
        id: Long,
        gesture: TouchInjectionScope.() -> Unit,
    ) {
        compose.onNodeWithText("Video $id").performTouchInput(gesture)
        compose.waitForIdle()
    }

    private fun show(state: FeedUiState) {
        compose.setContent {
            SimplePipeTheme {
                CompositionLocalProvider(LocalVideoDownloads provides downloads) {
                    FeedContent(
                        state = state.copy(filter = FeedFilter()),
                        onRefresh = {},
                        onGroupChange = {},
                        onWatchedChange = { id, watched -> watchedChange = id to watched },
                        onLoadMore = {},
                        onOpenSubscriptions = { openedSubscriptions++ },
                        onOpenChannel = {},
                    )
                }
            }
        }
    }

    private fun string(id: Int) = context.getString(id)

    private fun entry(id: Long) =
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
        )

    private class FakeDownloads : VideoDownloads {
        var state: DownloadState? = null
        val requested = mutableListOf<String>()

        override fun observeState(url: String): Flow<DownloadState?> = flowOf(state)

        override fun download(video: VideoItem) {
            requested += video.url
        }
    }
}
