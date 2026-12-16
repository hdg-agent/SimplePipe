package com.hdg.simplepipe.feature.player

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.Comment
import com.hdg.simplepipe.core.extractor.model.CommentSort
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.VideoDetails
import com.hdg.simplepipe.core.ui.Loadable
import com.hdg.simplepipe.core.ui.RemoteList
import com.hdg.simplepipe.core.ui.RemotePager
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

/**
 * What YouTube says about a video, beyond what the queue already knows.
 *
 * @property comments null until the user opens the comments.
 */
@Immutable
data class VideoDetailsUiState(
    val url: String? = null,
    val details: Loadable<VideoDetails> = Loadable.Loading,
    val comments: Loadable<CommentsSummary>? = null,
    val commentList: RemoteList<Comment> = RemoteList(),
    /** Replies shown under a comment, by comment id. */
    val replies: Map<String, RemoteList<Comment>> = emptyMap(),
    val commentSort: CommentSort = CommentSort.TOP,
)

data class CommentsSummary(
    val count: Long?,
    val isDisabled: Boolean,
)

/**
 * Loads the details panel of the playing video: its description, likes and related videos at
 * once, its comments only when asked (they cost requests that most views do not need).
 */
class VideoDetailsViewModel(
    private val youtube: YouTubeRepository,
) : ViewModel() {
    private val url = MutableStateFlow<String?>(null)
    private val details = MutableStateFlow<Loadable<VideoDetails>>(Loadable.Loading)
    private val comments = MutableStateFlow<Loadable<CommentsSummary>?>(null)
    private val replies = MutableStateFlow<Map<String, RemoteList<Comment>>>(emptyMap())
    private val commentSort = MutableStateFlow(CommentSort.TOP)
    private val pager = RemotePager(viewModelScope, key = Comment::id, loadNext = youtube::nextPage)

    // Work for the shown video only; cancelled when another video is shown.
    private val videoScope = viewModelScope + SupervisorJob(viewModelScope.coroutineContext.job)
    private val videoJob: Job get() = videoScope.coroutineContext.job

    val uiState: StateFlow<VideoDetailsUiState> =
        combine(url, details, comments, pager.state, replies, ::VideoDetailsUiState)
            .combine(commentSort) { state, sort -> state.copy(commentSort = sort) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), VideoDetailsUiState())

    /** Shows [videoUrl]; does nothing if it is already shown. */
    fun show(videoUrl: String) {
        if (url.value == videoUrl) return
        videoJob.cancelChildren()
        url.value = videoUrl
        comments.value = null
        replies.value = emptyMap()
        commentSort.value = CommentSort.TOP
        pager.reset()
        loadDetails()
    }

    fun loadDetails() {
        val videoUrl = url.value ?: return
        details.value = Loadable.Loading
        videoScope.launch {
            details.value =
                try {
                    Loadable.Loaded(youtube.video(videoUrl))
                } catch (exception: ExtractionException) {
                    Loadable.Failed(exception)
                }
        }
    }

    /** Loads the first page of comments, unless it is loaded or loading already. */
    fun loadComments() {
        if (comments.value.let { it is Loadable.Loaded || it is Loadable.Loading }) return
        fetchComments(knownCount = null)
    }

    /** Shows the comments in [sort] order, loading them again from YouTube. */
    fun setCommentSort(sort: CommentSort) {
        val loaded = (comments.value as? Loadable.Loaded)?.value ?: return
        if (commentSort.value == sort || loaded.isDisabled) return
        commentSort.value = sort
        fetchComments(knownCount = loaded.count)
    }

    /** [knownCount] stands in when YouTube does not repeat the count, as for the newest order. */
    private fun fetchComments(knownCount: Long?) {
        val videoUrl = url.value ?: return
        val sort = commentSort.value
        comments.value = Loadable.Loading
        replies.value = emptyMap()
        videoScope.launch {
            comments.value =
                try {
                    val loaded = youtube.comments(videoUrl, sort)
                    pager.reset(loaded.page)
                    Loadable.Loaded(CommentsSummary(loaded.count ?: knownCount, loaded.isDisabled))
                } catch (exception: ExtractionException) {
                    Loadable.Failed(exception)
                }
        }
    }

    fun loadMoreComments() = pager.loadMore()

    /** Shows the replies of [comment], or hides them when shown. */
    fun toggleReplies(comment: Comment) {
        val cursor = comment.replies ?: return
        if (comment.id in replies.value) {
            replies.update { it - comment.id }
        } else {
            replies.update { it + (comment.id to RemoteList(next = cursor)) }
            loadMoreReplies(comment.id)
        }
    }

    fun loadMoreReplies(commentId: String) {
        val list = replies.value[commentId] ?: return
        val next = list.next
        if (next == null || list.isLoadingMore) return
        updateReplies(commentId) { it.copy(isLoadingMore = true, loadMoreError = null) }
        videoScope.launch {
            try {
                val page = youtube.nextPage(next)
                updateReplies(
                    commentId,
                ) { it.copy(items = it.items + page.items, next = page.next, isLoadingMore = false) }
            } catch (exception: ExtractionException) {
                updateReplies(commentId) { it.copy(isLoadingMore = false, loadMoreError = exception) }
            }
        }
    }

    /** Changes the replies of [commentId] if they are still shown. */
    private fun updateReplies(
        commentId: String,
        change: (RemoteList<Comment>) -> RemoteList<Comment>,
    ) = replies.update { all -> all[commentId]?.let { all + (commentId to change(it)) } ?: all }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
