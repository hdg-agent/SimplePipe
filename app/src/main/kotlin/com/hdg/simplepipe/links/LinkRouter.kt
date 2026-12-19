package com.hdg.simplepipe.links

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import com.hdg.simplepipe.core.extractor.YouTubeLinks
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.YouTubeLink
import com.hdg.simplepipe.core.ui.ExternalLinks
import com.hdg.simplepipe.core.ui.LinkOpener
import com.hdg.simplepipe.core.ui.VideoPlayback
import com.hdg.simplepipe.core.ui.messageRes
import com.hdg.simplepipe.navigation.ChannelRoute
import com.hdg.simplepipe.navigation.PlaylistRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import com.hdg.simplepipe.core.ui.R as UiR

/**
 * Opens links in SimplePipe: a YouTube video plays (from the link's time, if any), a channel
 * or a playlist opens its screen. Serves the links tapped in the app (descriptions, comments,
 * search field) and the ones other apps share or open with SimplePipe.
 *
 * A video is read before it plays, so that the queue, the notification and the history get
 * its title and thumbnail; the player reuses that read (`CachingYouTubeRepository`).
 * [isResolving] is true meanwhile. A failure shows a message that offers the browser instead.
 */
@Stable
internal class LinkRouter(
    private val context: Context,
    private val youtube: YouTubeRepository,
    private val playback: VideoPlayback,
    private val navigate: (NavKey) -> Unit,
    private val snackbar: SnackbarHostState,
    private val scope: CoroutineScope,
) : LinkOpener {
    var isResolving by mutableStateOf(false)
        private set

    private var resolution: Job? = null

    /** A link tapped in the app: anything that is not YouTube's opens in the browser. */
    override fun open(url: String) {
        val link = YouTubeLinks.parse(url)
        if (link == null) {
            ExternalLinks.openInBrowser(context, url)
        } else {
            open(link)
        }
    }

    /**
     * A link from another app. Anything that is not a YouTube link is refused with a message:
     * sending it to the browser could hand it back to the app that shared it.
     */
    fun openIncoming(text: String) {
        val link = YouTubeLinks.parse(text)
        if (link == null) {
            scope.launch { snackbar.showSnackbar(context.getString(UiR.string.ui_error_unsupported_url)) }
        } else {
            open(link)
        }
    }

    private fun open(link: YouTubeLink) {
        when (link) {
            is YouTubeLink.Channel -> navigate(ChannelRoute(link.url))
            is YouTubeLink.Playlist -> navigate(PlaylistRoute(link.url))
            is YouTubeLink.Video -> play(link)
        }
    }

    private fun play(link: YouTubeLink.Video) {
        // The last link wins: a second tap does not queue a second video.
        resolution?.cancel()
        resolution =
            scope.launch {
                val self = coroutineContext.job
                // A cancelled resolution must not hide the progress of the one that replaced it.
                val done = { if (resolution === self) isResolving = false }
                isResolving = true
                try {
                    val video = youtube.video(link.url).item
                    done()
                    playback.play(
                        queue = listOf(video),
                        startIndex = 0,
                        startPositionMs = link.startSeconds?.times(MILLIS_PER_SECOND),
                    )
                } catch (exception: ExtractionException) {
                    done()
                    offerBrowser(link.url, exception)
                } finally {
                    done()
                }
            }
    }

    private suspend fun offerBrowser(
        url: String,
        exception: ExtractionException,
    ) {
        val result =
            snackbar.showSnackbar(
                message = context.getString(exception.messageRes()),
                actionLabel = context.getString(UiR.string.ui_open_in_browser),
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
        if (result == SnackbarResult.ActionPerformed) ExternalLinks.openInBrowser(context, url)
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
    }
}
