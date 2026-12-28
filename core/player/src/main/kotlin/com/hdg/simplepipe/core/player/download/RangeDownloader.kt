package com.hdg.simplepipe.core.player.download

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Downloads a file with successive range requests, continuing from the bytes already in the
 * destination. YouTube slows down a request for a whole stream to about its playback speed;
 * bounded ranges, like those its own clients ask for, come at full speed.
 */
internal class RangeDownloader(
    private val client: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher,
    private val rangeBytes: Long = RANGE_BYTES,
) {
    /**
     * Completes [file] with the content of [url]. [onProgress] receives the size of the file
     * after each read, and its final size when the server gives it.
     */
    suspend fun download(
        url: String,
        file: File,
        onProgress: suspend (bytes: Long, total: Long?) -> Unit,
    ) {
        try {
            var complete = false
            while (!complete) complete = downloadRange(url, file, onProgress)
            // Deleted meanwhile, then asked for again: the bytes went to a file that is gone.
            if (!file.exists()) throw IOException("The file was deleted during its download")
        } catch (exception: IOException) {
            // Interrupted reads fail with an IOException: a cancellation, not a network error.
            currentCoroutineContext().ensureActive()
            throw exception
        }
    }

    /** Downloads the next range; returns whether the file is complete. */
    private suspend fun downloadRange(
        url: String,
        file: File,
        onProgress: suspend (Long, Long?) -> Unit,
    ): Boolean {
        val start = file.length()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Range", "bytes=$start-${start + rangeBytes - 1}")
                .build()
        return runInterruptible(ioDispatcher) { client.newCall(request).execute() }.use { response ->
            when (response.code) {
                HTTP_PARTIAL -> {
                    val total = response.totalBytes()
                    val end = response.appendTo(file, start, total, onProgress)
                    if (end == start) throw IOException("Empty answer at $start of $total bytes")
                    // Without a total, a range that comes back short is the last one.
                    if (total != null) end >= total else end - start < rangeBytes
                }

                // The server ignores ranges: it sends the whole file.
                HTTP_OK -> {
                    val total = response.body.contentLength().takeIf { it >= 0 }
                    response.appendTo(file, 0, total, onProgress)
                    true
                }

                HTTP_RANGE_NOT_SATISFIABLE -> {
                    if (response.totalBytes() != start) {
                        file.delete()
                        throw IOException("The file does not have $start bytes on the server")
                    }
                    onProgress(start, start)
                    true
                }

                else -> {
                    throw HttpStatusException(response.code)
                }
            }
        }
    }

    /** Writes the body from byte [start] of [file], and returns the resulting size. */
    private suspend fun Response.appendTo(
        file: File,
        start: Long,
        total: Long?,
        onProgress: suspend (Long, Long?) -> Unit,
    ): Long {
        val buffer = ByteArray(BUFFER_BYTES)
        var size = start
        val source = body.source()
        runInterruptible(ioDispatcher) { FileOutputStream(file, start > 0) }.use { output ->
            while (true) {
                val read =
                    runInterruptible(ioDispatcher) {
                        source.read(buffer).also { if (it > 0) output.write(buffer, 0, it) }
                    }
                if (read < 0) break
                size += read
                onProgress(size, total)
            }
        }
        return size
    }

    /** The size of the whole file: what follows the slash, whether the range is satisfiable or not. */
    private fun Response.totalBytes(): Long? = header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()

    private companion object {
        const val RANGE_BYTES = 10L * 1024 * 1024
        const val BUFFER_BYTES = 64 * 1024
        const val HTTP_OK = 200
        const val HTTP_PARTIAL = 206
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
    }
}

/** The server refused the file; 403 usually means that the stream URL is no longer valid. */
internal class HttpStatusException(
    val code: Int,
) : IOException("HTTP $code")
