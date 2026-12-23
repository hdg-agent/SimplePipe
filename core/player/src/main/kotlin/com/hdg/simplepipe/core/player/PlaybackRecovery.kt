package com.hdg.simplepipe.core.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.annotation.OptIn
import androidx.core.content.getSystemService
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Resumes playback by itself, at the same position, after the failures that trying again fixes
 * (ADR 0018):
 * - YouTube refuses the stream URLs (403): they expired, or the device changed network, since
 *   they are tied to the IP address that extracted them. The video is extracted again;
 * - the connection was lost: playback resumes once a network is back, if that takes less than
 *   [NETWORK_WAIT].
 *
 * Whatever the failure, the extracted URLs are dropped ([forgetVideo]), so that the user's own
 * retry gets new ones too. Runs on the player's application thread.
 */
internal class PlaybackRecovery(
    private val player: Player,
    private val scope: CoroutineScope,
    private val forgetVideo: suspend (url: String) -> Unit,
    private val awaitNetwork: suspend () -> Unit,
    private val policy: RecoveryPolicy = RecoveryPolicy(),
) : Player.Listener {
    private var recovery: Job? = null

    override fun onPlayerError(error: PlaybackException) {
        val url = player.currentMediaItem?.mediaId ?: return
        val failure = error.recoverableFailure()
        val retryDelay = failure?.let(policy::nextDelay)
        recovery?.cancel()
        recovery =
            scope.launch {
                forgetVideo(url)
                if (retryDelay == null) return@launch
                if (failure == RecoverableFailure.NETWORK) {
                    withTimeoutOrNull(NETWORK_WAIT) { awaitNetwork() } ?: return@launch
                }
                delay(retryDelay)
                // The user may have retried, moved on or closed the player meanwhile.
                val stillFailed = player.playerError != null && player.currentMediaItem?.mediaId == url
                // Preparing again after an error resolves the source again and keeps the position.
                if (stillFailed) player.prepare()
            }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) policy.onPlaying()
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        policy.onNewVideo()
    }

    private companion object {
        /** As long as Media3 keeps the service in the foreground after a failure. */
        val NETWORK_WAIT = 10.minutes
    }
}

internal enum class RecoverableFailure {
    /** YouTube no longer accepts the stream URLs. */
    EXPIRED_URLS,

    /** The connection failed, while extracting or while playing. */
    NETWORK,
}

/** The kind of failure if trying again may fix it, else null. */
@OptIn(UnstableApi::class)
internal fun PlaybackException.recoverableFailure(): RecoverableFailure? {
    val causes = generateSequence<Throwable>(this) { it.cause }.take(MAX_CAUSES).toList()
    val refused =
        causes.any { it is HttpDataSource.InvalidResponseCodeException && it.responseCode in EXPIRED_URL_CODES }
    val disconnected =
        errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
            causes.any { it is ExtractionException.Network }
    return when {
        refused -> RecoverableFailure.EXPIRED_URLS
        disconnected -> RecoverableFailure.NETWORK
        else -> null
    }
}

/**
 * How often playback may recover by itself, so that a lasting failure ends with an error message
 * rather than with an endless loop of extractions.
 */
internal class RecoveryPolicy(
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var networkFailures = 0
    private val refusals = ArrayDeque<Long>()

    /** How long to wait before trying again after [failure], or null to give up. */
    fun nextDelay(failure: RecoverableFailure): Duration? =
        when (failure) {
            // Playing a little between two failures proves nothing here: the first seconds may
            // come from the disk cache. New URLs are tried twice per period at most.
            RecoverableFailure.EXPIRED_URLS -> {
                val now = clock()
                while (refusals.isNotEmpty() && now - refusals.first() >= REFUSAL_PERIOD.inWholeMilliseconds) {
                    refusals.removeFirst()
                }
                if (refusals.size < MAX_REFUSALS) Duration.ZERO.also { refusals += now } else null
            }

            RecoverableFailure.NETWORK -> {
                NETWORK_DELAYS.getOrNull(networkFailures)?.also { networkFailures++ }
            }
        }

    /** Playback works again: the next network failure is a new one. */
    fun onPlaying() {
        networkFailures = 0
    }

    fun onNewVideo() {
        networkFailures = 0
        refusals.clear()
    }

    private companion object {
        val NETWORK_DELAYS = listOf(1.seconds, 3.seconds, 10.seconds)
        const val MAX_REFUSALS = 2
        val REFUSAL_PERIOD = 5.minutes
    }
}

/** Returns once the device has a default network, at once if it has one already. */
internal suspend fun Context.awaitNetwork() {
    val connectivity = checkNotNull(getSystemService<ConnectivityManager>())
    suspendCancellableCoroutine<Unit> { continuation ->
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                private var done = false

                override fun onAvailable(network: Network) {
                    if (done) return
                    done = true
                    connectivity.unregisterNetworkCallback(this)
                    continuation.resume(Unit)
                }
            }
        connectivity.registerDefaultNetworkCallback(callback)
        continuation.invokeOnCancellation {
            // Already unregistered when the network came at the same moment.
            runCatching { connectivity.unregisterNetworkCallback(callback) }
        }
    }
}

private val EXPIRED_URL_CODES = setOf(403, 410)
private const val MAX_CAUSES = 8
