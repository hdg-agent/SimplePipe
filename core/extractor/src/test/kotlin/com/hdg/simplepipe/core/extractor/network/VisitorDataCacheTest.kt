package com.hdg.simplepipe.core.extractor.network

import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import kotlin.time.Duration.Companion.hours

class VisitorDataCacheTest {
    private var now = 0L
    private val cache = VisitorDataCache(ttl = 6.hours, clock = { now })

    @Test
    fun aVisitorIdentityIsReusedUntilItExpires() {
        val response = response("""{"responseContext":{"visitorData":"v1"}}""")
        cache.store(visitorRequest(), response)

        assertSame(response, cache.cached(visitorRequest()))
        now += 6.hours.inWholeMilliseconds
        assertNull(cache.cached(visitorRequest()))
    }

    @Test
    fun anotherClientGetsItsOwnIdentity() {
        cache.store(visitorRequest(body = WEB), response("""{"visitorData":"v1"}"""))

        assertNull(cache.cached(visitorRequest(body = VISION_OS)))
        assertNull(cache.cached(visitorRequest(body = WEB, userAgent = "other")))
    }

    @Test
    fun onlyVisitorIdentityAnswersAreKept() {
        cache.store(visitorRequest(), response("""{"error":{}}""", code = 429))
        cache.store(visitorRequest(), response("""{}"""))
        val player = Request.newBuilder().post("$API/player?prettyPrint=false", WEB.toByteArray()).build()
        cache.store(player, response("""{"visitorData":"v1"}"""))

        assertNull(cache.cached(visitorRequest()))
        assertNull(cache.cached(player))
    }

    @Test
    fun clearingForgetsEveryIdentity() {
        cache.store(visitorRequest(), response("""{"visitorData":"v1"}"""))

        cache.clear()

        assertNull(cache.cached(visitorRequest()))
    }

    private fun visitorRequest(
        body: String = WEB,
        userAgent: String = "agent",
    ): Request =
        Request
            .newBuilder()
            .post("$API/visitor_id?prettyPrint=false", body.toByteArray())
            .setHeader("User-Agent", userAgent)
            .build()

    private fun response(
        body: String,
        code: Int = 200,
    ) = Response(code, "", emptyMap(), body, "$API/visitor_id")

    private companion object {
        const val API = "https://www.youtube.com/youtubei/v1"
        const val WEB = """{"context":{"client":{"clientName":"WEB"}}}"""
        const val VISION_OS = """{"context":{"client":{"clientName":"VISIONOS"}}}"""
    }
}
