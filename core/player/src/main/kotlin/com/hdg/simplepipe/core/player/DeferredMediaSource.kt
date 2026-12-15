package com.hdg.simplepipe.core.player

import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.CompositeMediaSource
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * A media source that finds its real source only when it is prepared, by calling [resolve].
 *
 * ExoPlayer prepares playlist items lazily (the default), so only the playing item and the next
 * one are resolved: a long queue costs no extraction until it plays, and a resolved item's
 * stream URLs are fresh when it starts.
 */
@OptIn(UnstableApi::class)
internal class DeferredMediaSource(
    private val mediaItem: MediaItem,
    private val scope: CoroutineScope,
    private val resolve: suspend (MediaItem) -> MediaSource,
) : CompositeMediaSource<Void>() {
    private var resolution: Job? = null
    private var child: MediaSource? = null
    private var error: IOException? = null

    override fun getMediaItem(): MediaItem = mediaItem

    override fun prepareSourceInternal(mediaTransferListener: TransferListener?) {
        super.prepareSourceInternal(mediaTransferListener)
        // Child sources must be prepared on the playback thread, which calls this method.
        val playbackThread: Handler = Util.createHandlerForCurrentLooper()
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                val self = coroutineContext.job
                try {
                    val source = resolve(mediaItem)
                    // Ignore a resolution that ends after the source was released.
                    playbackThread.post {
                        if (resolution === self) {
                            child = source
                            prepareChildSource(null, source)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    playbackThread.post {
                        // Always wrapped: its message names the whole chain of causes.
                        if (resolution === self) error = ResolutionException(exception)
                    }
                }
            }
        resolution = job
        job.start()
    }

    @Throws(IOException::class)
    override fun maybeThrowSourceInfoRefreshError() {
        error?.let { throw it }
        super.maybeThrowSourceInfoRefreshError()
    }

    override fun onChildSourceInfoRefreshed(
        childSourceId: Void?,
        mediaSource: MediaSource,
        newTimeline: Timeline,
    ) {
        refreshSourceInfo(newTimeline)
    }

    override fun createPeriod(
        id: MediaSource.MediaPeriodId,
        allocator: Allocator,
        startPositionUs: Long,
    ): MediaPeriod =
        checkNotNull(child) {
            "Period requested before resolution"
        }.createPeriod(id, allocator, startPositionUs)

    override fun releasePeriod(mediaPeriod: MediaPeriod) {
        checkNotNull(child).releasePeriod(mediaPeriod)
    }

    override fun releaseSourceInternal() {
        resolution?.cancel()
        resolution = null
        child = null
        error = null
        super.releaseSourceInternal()
    }

    /** Creates a [DeferredMediaSource] for every playlist item. */
    class Factory(
        private val scope: CoroutineScope,
        private val resolve: suspend (MediaItem) -> MediaSource,
    ) : MediaSource.Factory {
        override fun setDrmSessionManagerProvider(
            drmSessionManagerProvider: DrmSessionManagerProvider,
        ): MediaSource.Factory = this

        override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy): MediaSource.Factory =
            this

        override fun getSupportedTypes(): IntArray = intArrayOf()

        override fun createMediaSource(mediaItem: MediaItem): MediaSource =
            DeferredMediaSource(mediaItem, scope, resolve)
    }
}

/**
 * The video could not be prepared for playback; [cause] tells why (often an extraction error).
 * The message names every cause, because only the message reaches the app's screens: the
 * session sends errors to them without their causes.
 */
class ResolutionException(
    cause: Throwable,
) : IOException(cause.describeChain(), cause)

/** `Name: message ← Name: message …` for this throwable and its causes, innermost last. */
fun Throwable.describeChain(): String =
    generateSequence(this) { it.cause }
        .take(MAX_CHAIN)
        .joinToString(separator = " ← ") { throwable ->
            listOfNotNull(throwable.javaClass.simpleName, throwable.message).joinToString(": ")
        }

private const val MAX_CHAIN = 4
