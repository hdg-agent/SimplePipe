package com.hdg.simplepipe.core.extractor.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

class YouTubeSessionTest {
    private var now = 0L
    private val saved = mutableListOf<String?>()
    private val session =
        YouTubeSession(
            onCookiesChange = { saved += it },
            clock = { now },
            baseCooldown = 2.minutes,
            maxCooldown = 10.minutes,
        )

    @Test
    fun aRateLimitPausesUntilItsCooldownEnds() {
        session.onRateLimited(URL)

        assertTrue(session.isCoolingDown())
        now += 2.minutes.inWholeMilliseconds
        assertFalse(session.isCoolingDown())
        assertEquals(URL, session.block.value?.verificationUrl)
    }

    @Test
    fun cooldownDoublesOnEachRateLimitInARowUpToItsMaximum() {
        val cooldowns =
            (1..5).map {
                session.onRateLimited(URL)
                session.block.value!!.let { it.until - it.blockedAt }
            }

        assertEquals(listOf(2, 4, 8, 10, 10).map { it.minutes.inWholeMilliseconds }, cooldowns)
    }

    @Test
    fun retryAfterIsHonouredWhenLonger() {
        session.onRateLimited(URL, retryAfter = 30.minutes)

        assertEquals(30.minutes.inWholeMilliseconds, session.block.value!!.until)
    }

    @Test
    fun aSuccessEndsTheBlockAndResetsTheBackoff() {
        session.onRateLimited(URL)
        session.onRateLimited(URL)

        session.onSuccess()

        assertNull(session.block.value)
        assertFalse(session.isCoolingDown())
        session.onRateLimited(URL)
        assertEquals(1, session.block.value!!.strikes)
    }

    @Test
    fun anAnswerToARequestSentBeforeTheBlockDoesNotEndIt() {
        val seen = session.block.value
        session.onRateLimited(URL)

        session.onSuccess(seen)

        assertTrue(session.isCoolingDown())
    }

    @Test
    fun requestsRateLimitedTogetherCountOnce() {
        val seen = session.block.value

        repeat(3) { session.onRateLimited(URL, seen = seen) }

        assertEquals(1, session.block.value!!.strikes)
    }

    @Test
    fun verificationKeepsMergedCookiesAndEndsTheBlock() {
        session.onRateLimited(URL)

        session.onVerified("GOOGLE_ABUSE_EXEMPTION=ID=1; VISITOR_INFO1_LIVE=a")
        session.onVerified("VISITOR_INFO1_LIVE=b; YSC=c")

        val expected = "GOOGLE_ABUSE_EXEMPTION=ID=1; VISITOR_INFO1_LIVE=b; YSC=c"
        assertEquals(expected, session.verificationCookies)
        assertEquals(expected, saved.last())
        assertNull(session.block.value)
    }

    @Test
    fun unrelatedCookiesAreIgnored() {
        session.onVerified("CONSENT=YES+")

        assertNull(session.verificationCookies)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun clearingForgetsTheCookies() {
        session.onVerified("GOOGLE_ABUSE_EXEMPTION=ID=1")

        session.clearVerification()

        assertNull(session.verificationCookies)
        assertNull(saved.last())
    }

    private companion object {
        const val URL = "https://www.youtube.com/"
    }
}
