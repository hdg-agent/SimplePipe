package com.hdg.simplepipe.feature.player

import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.Availability
import com.hdg.simplepipe.core.extractor.model.ChannelDetails
import com.hdg.simplepipe.core.extractor.model.Comment
import com.hdg.simplepipe.core.extractor.model.CommentSort
import com.hdg.simplepipe.core.extractor.model.Comments
import com.hdg.simplepipe.core.extractor.model.Description
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PageCursor
import com.hdg.simplepipe.core.extractor.model.Playback
import com.hdg.simplepipe.core.extractor.model.PlaylistDetails
import com.hdg.simplepipe.core.extractor.model.SearchFilter
import com.hdg.simplepipe.core.extractor.model.SearchResults
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.extractor.model.VideoType
import com.hdg.simplepipe.core.ui.Loadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class VideoDetailsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val youtube = FakeRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun showingAVideoLoadsItsDetailsOnce() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.show(VIDEO_A)
            viewModel.show(VIDEO_A)
            advanceUntilIdle()

            assertEquals(listOf(VIDEO_A), youtube.videoCalls)
            assertEquals(VIDEO_A, (viewModel.uiState.value.details as Loadable.Loaded).value.item.url)
            assertNull("Comments load only when asked", viewModel.uiState.value.comments)
        }

    @Test
    fun commentsLoadOnDemandAndRepliesToggle() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.show(VIDEO_A)
            viewModel.loadComments()
            viewModel.loadComments()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(listOf(VIDEO_A), youtube.commentCalls)
            assertEquals(CommentsSummary(count = 2, isDisabled = false), (state.comments as Loadable.Loaded).value)
            val withReplies = state.commentList.items.first()

            viewModel.toggleReplies(withReplies)
            advanceUntilIdle()
            assertEquals(
                listOf("reply"),
                viewModel.uiState.value.replies[withReplies.id]
                    ?.items
                    ?.map { it.id },
            )

            viewModel.toggleReplies(withReplies)
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.replies
                    .isEmpty(),
            )
        }

    @Test
    fun theCommentSortReloadsAndKeepsTheCount() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.show(VIDEO_A)
            viewModel.setCommentSort(CommentSort.NEWEST) // Ignored before the comments load.
            viewModel.loadComments()
            advanceUntilIdle()

            viewModel.setCommentSort(CommentSort.NEWEST)
            viewModel.setCommentSort(CommentSort.NEWEST)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(listOf(CommentSort.TOP, CommentSort.NEWEST), youtube.commentSorts)
            assertEquals(CommentSort.NEWEST, state.commentSort)
            assertEquals(CommentsSummary(count = 2, isDisabled = false), (state.comments as Loadable.Loaded).value)

            viewModel.show(VIDEO_B)
            advanceUntilIdle()
            assertEquals(CommentSort.TOP, viewModel.uiState.value.commentSort)
        }

    @Test
    fun anotherVideoStartsOver() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.show(VIDEO_A)
            viewModel.loadComments()
            advanceUntilIdle()

            viewModel.show(VIDEO_B)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(VIDEO_B, state.url)
            assertEquals(VIDEO_B, (state.details as Loadable.Loaded).value.item.url)
            assertNull(state.comments)
            assertTrue(state.commentList.items.isEmpty())
        }

    @Test
    fun aFailureCanBeRetried() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            youtube.failing = true
            viewModel.show(VIDEO_A)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.details is Loadable.Failed)

            youtube.failing = false
            viewModel.loadDetails()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.details is Loadable.Loaded)
        }

    /** A view model whose state is collected, as the screen does. */
    private fun TestScope.viewModel(): VideoDetailsViewModel =
        VideoDetailsViewModel(youtube).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        }

    private class FakeRepository : YouTubeRepository {
        val videoCalls = mutableListOf<String>()
        val commentCalls = mutableListOf<String>()
        val commentSorts = mutableListOf<CommentSort>()
        var failing = false
        private val replies = PageCursor<Comment> { error("Loaded through nextPage") }

        override suspend fun video(url: String): VideoDetails {
            videoCalls += url
            if (failing) throw ExtractionException.Network(IOException("offline"))
            return details(url)
        }

        override suspend fun comments(
            videoUrl: String,
            sort: CommentSort,
        ): Comments {
            commentCalls += videoUrl
            commentSorts += sort
            return Comments(
                // YouTube does not repeat the count in the newest order.
                count = if (sort == CommentSort.TOP) 2 else null,
                isDisabled = false,
                page = ListPage(listOf(comment("first", replies), comment("second", null)), next = null),
            )
        }

        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> nextPage(cursor: PageCursor<T>): ListPage<T> {
            check(cursor === replies)
            return ListPage(listOf(comment("reply", null)), next = null) as ListPage<T>
        }

        override suspend fun search(
            query: String,
            filter: SearchFilter,
        ): SearchResults = throw UnsupportedOperationException()

        override suspend fun searchSuggestions(query: String): List<String> = throw UnsupportedOperationException()

        override suspend fun channel(url: String): ChannelDetails = throw UnsupportedOperationException()

        override suspend fun channelFeed(url: String): List<VideoItem> = throw UnsupportedOperationException()

        override suspend fun playlist(url: String): PlaylistDetails = throw UnsupportedOperationException()
    }

    private companion object {
        const val VIDEO_A = "https://www.youtube.com/watch?v=a"
        const val VIDEO_B = "https://www.youtube.com/watch?v=b"

        fun comment(
            id: String,
            replies: PageCursor<Comment>?,
        ) = Comment(
            id = id,
            text = Description(id, Description.Format.PLAIN_TEXT),
            authorName = "Author",
            authorUrl = null,
            authorAvatarUrl = null,
            isAuthorVerified = false,
            isByUploader = false,
            likeCount = null,
            uploadDate = null,
            isPinned = false,
            isHeartedByUploader = false,
            isEdited = false,
            replyCount = if (replies != null) 1 else null,
            replies = replies,
        )

        fun details(url: String) =
            VideoDetails(
                item =
                    VideoItem(
                        url = url,
                        title = url,
                        type = VideoType.VIDEO,
                        durationSeconds = 1,
                        uploaderName = null,
                        uploaderUrl = null,
                        thumbnailUrl = null,
                        viewCount = null,
                        uploadDate = null,
                        isShort = false,
                        availability = Availability.PUBLIC,
                    ),
                description = Description("", Description.Format.PLAIN_TEXT),
                likeCount = null,
                uploaderAvatarUrl = null,
                uploaderSubscriberCount = null,
                isUploaderVerified = false,
                ageLimit = 0,
                category = null,
                tags = emptyList(),
                relatedVideos = emptyList(),
                playback = Playback(source = null, subtitles = emptyList()),
            )
    }
}
