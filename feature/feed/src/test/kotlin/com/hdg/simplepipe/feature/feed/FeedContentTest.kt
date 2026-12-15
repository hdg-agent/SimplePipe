package com.hdg.simplepipe.feature.feed

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.model.FeedFilter
import com.hdg.simplepipe.core.data.model.VideoEntry
import com.hdg.simplepipe.core.data.model.WatchedFilter
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.hdg.simplepipe.core.ui.R as UiR

/** The feed on Robolectric: empty states, the watched toggle and the watched filter in the top bar. */
@RunWith(RobolectricTestRunner::class)
class FeedContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var openedSubscriptions = 0
    private var watchedFilter: WatchedFilter? = null
    private var watchedChange: Pair<Long, Boolean>? = null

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

    private fun show(state: FeedUiState) {
        compose.setContent {
            SimplePipeTheme {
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
}
