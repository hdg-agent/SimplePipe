package com.hdg.simplepipe.core.extractor.internal

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps the [maxEntries] results used last, each for [ttlMillis], and lets concurrent callers of
 * the same key share one load.
 *
 * Failures are not kept: the next call tries again. Loads run in [scope], so a caller that is
 * cancelled does not cancel the load for the others.
 */
internal class SharedCache<T>(
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val ttlMillis: Long,
    private val maxEntries: Int,
) {
    private class Entry<T>(
        val result: Deferred<T>,
        val createdAt: Long,
    )

    private val mutex = Mutex()

    // Access order: the least recently used entry comes first.
    private val entries = LinkedHashMap<String, Entry<T>>(maxEntries, LOAD_FACTOR, true)

    suspend fun get(
        key: String,
        load: suspend () -> T,
    ): T {
        val entry =
            mutex.withLock {
                val now = clock()
                entries[key]?.takeIf { now - it.createdAt < ttlMillis && !it.result.isFailed() }
                    ?: Entry(scope.async { load() }, now).also { fresh ->
                        entries[key] = fresh
                        if (entries.size > maxEntries) entries.remove(entries.keys.first())
                    }
            }
        return entry.result.await()
    }

    /** Forgets the result of [key]; callers already waiting for it still get it. */
    suspend fun remove(key: String) {
        mutex.withLock { entries.remove(key) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun Deferred<*>.isFailed(): Boolean = isCompleted && getCompletionExceptionOrNull() != null

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}
