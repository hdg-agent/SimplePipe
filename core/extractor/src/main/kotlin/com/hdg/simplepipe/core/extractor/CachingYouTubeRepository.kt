package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.model.VideoDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shares [video] results for a short time. Opening a video extracts it twice at the same
 * moment, once for the player and once for the details panel; extraction takes several
 * requests, so both callers share one, and the result is kept for [ttlMillis].
 *
 * Failures are not kept: the next call tries again. Extraction runs in [scope], so a caller
 * that is cancelled does not cancel it for the others. Stream URLs expire hours after
 * extraction, far beyond [ttlMillis].
 */
internal class CachingYouTubeRepository(
    private val delegate: YouTubeRepository,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) : YouTubeRepository by delegate {
    private class Entry(
        val result: Deferred<VideoDetails>,
        val createdAt: Long,
    )

    private val mutex = Mutex()

    // Access order: the least recently used entry comes first.
    private val entries = LinkedHashMap<String, Entry>(maxEntries, LOAD_FACTOR, true)

    override suspend fun video(url: String): VideoDetails {
        val entry =
            mutex.withLock {
                val now = clock()
                entries[url]?.takeIf { now - it.createdAt < ttlMillis && !it.result.isFailed() }
                    ?: Entry(scope.async { delegate.video(url) }, now).also { fresh ->
                        entries[url] = fresh
                        if (entries.size > maxEntries) entries.remove(entries.keys.first())
                    }
            }
        return entry.result.await()
    }

    private fun Deferred<*>.isFailed(): Boolean = isCompleted && getCompletionExceptionOrNull() != null

    private companion object {
        const val DEFAULT_TTL_MILLIS = 5 * 60_000L
        const val DEFAULT_MAX_ENTRIES = 8
        const val LOAD_FACTOR = 0.75f
    }
}
