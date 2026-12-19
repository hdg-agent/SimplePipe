package com.hdg.simplepipe.core.extractor.network

import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Reuses YouTube's visitor identities.
 *
 * NewPipe Extractor asks YouTube for a new `visitorData` (`youtubei/v1/visitor_id`) before each
 * player request: opening one video makes two such calls, one per client it imitates. From
 * YouTube's side, one IP then shows a new visitor for every video, a pattern no browser has and
 * that YouTube rate limits. A browser keeps its visitor identity for months; SimplePipe keeps
 * each one for [ttl].
 *
 * Requests are matched on their URL, body and user agent: the body holds the client, its
 * version, language and country, but no video id, so a change of any of them asks again.
 */
internal class VisitorDataCache(
    private val ttl: Duration = 6.hours,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Key(
        val url: String,
        val body: String,
        val userAgent: String?,
    )

    private class Entry(
        val response: Response,
        val storedAt: Long,
    )

    private val entries = HashMap<Key, Entry>()

    /** The stored answer to [request], if it asks for a visitor identity and one is still fresh. */
    fun cached(request: Request): Response? {
        val key = keyOf(request) ?: return null
        return synchronized(entries) {
            val entry = entries[key] ?: return null
            if (clock() - entry.storedAt < ttl.inWholeMilliseconds) {
                entry.response
            } else {
                entries.remove(key)
                null
            }
        }
    }

    /** Keeps [response] when it answers a visitor identity request with one. */
    fun store(
        request: Request,
        response: Response,
    ) {
        val key = keyOf(request) ?: return
        if (response.responseCode() != HTTP_OK || VISITOR_DATA !in response.responseBody()) return
        synchronized(entries) { entries[key] = Entry(response, clock()) }
    }

    /** Forgets every identity, for instance once YouTube rate limited them. */
    fun clear() {
        synchronized(entries) { entries.clear() }
    }

    private fun keyOf(request: Request): Key? {
        val url = request.url()
        if (request.httpMethod() != "POST" || VISITOR_ID_PATH !in url) return null
        val body = request.dataToSend()?.toString(Charsets.UTF_8).orEmpty()
        val userAgent = request.headers().entries.firstOrNull { it.key.equals(USER_AGENT, ignoreCase = true) }
        return Key(url, body, userAgent?.value?.firstOrNull())
    }

    private companion object {
        const val VISITOR_ID_PATH = "/youtubei/v1/visitor_id"
        const val VISITOR_DATA = "visitorData"
        const val USER_AGENT = "User-Agent"
        const val HTTP_OK = 200
    }
}
