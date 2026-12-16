package com.hdg.simplepipe.core.extractor.model

/**
 * The comments of a video.
 *
 * @property count total number of comments YouTube reports, or null when unknown.
 * @property isDisabled true when the uploader turned comments off, or for a live stream (its
 *   comments are a live chat); [page] is then empty.
 * @property page first page of top-level comments, in the order asked for (see [CommentSort]).
 */
data class Comments(
    val count: Long?,
    val isDisabled: Boolean,
    val page: ListPage<Comment>,
)

/** The order of a video's comments, as YouTube's own sort menu offers it. */
enum class CommentSort {
    /** YouTube's "Top comments": relevance, mostly likes and replies. The default. */
    TOP,

    /** Most recent first. */
    NEWEST,
}

/**
 * A comment or a reply.
 *
 * @property id YouTube's comment id, unique per video.
 * @property isByUploader true when the video's uploader wrote it.
 * @property isHeartedByUploader true when the uploader gave it a heart.
 * @property replyCount number of replies; null when there are none or YouTube did not say.
 * @property replies first page of replies, loaded through
 *   [YouTubeRepository.nextPage][com.hdg.simplepipe.core.extractor.YouTubeRepository.nextPage];
 *   null when there are none.
 */
data class Comment(
    val id: String,
    val text: Description,
    val authorName: String,
    val authorUrl: String?,
    val authorAvatarUrl: String?,
    val isAuthorVerified: Boolean,
    val isByUploader: Boolean,
    val likeCount: Long?,
    val uploadDate: UploadDate?,
    val isPinned: Boolean,
    val isHeartedByUploader: Boolean,
    val isEdited: Boolean,
    val replyCount: Long?,
    val replies: PageCursor<Comment>?,
)
