package com.hdg.simplepipe.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class RecoveryPolicyTest {
    private var now = 0L
    private val policy = RecoveryPolicy(clock = { now })

    @Test
    fun refusedUrlsAreReplacedTwicePerPeriodAtMost() {
        assertEquals(Duration.ZERO, policy.nextDelay(RecoverableFailure.EXPIRED_URLS))
        policy.onPlaying()
        assertEquals(Duration.ZERO, policy.nextDelay(RecoverableFailure.EXPIRED_URLS))
        policy.onPlaying()
        assertNull("Playing from the cache is not a success", policy.nextDelay(RecoverableFailure.EXPIRED_URLS))

        now += 5.minutes.inWholeMilliseconds

        assertNotNull(policy.nextDelay(RecoverableFailure.EXPIRED_URLS))
    }

    @Test
    fun networkFailuresInARowAreRetriedLessAndLessOften() {
        val delays = generateSequence { policy.nextDelay(RecoverableFailure.NETWORK) }.take(10).toList()

        assertEquals(3, delays.size)
        assertEquals(delays.sorted(), delays)
    }

    @Test
    fun playingAgainMakesTheNextNetworkFailureANewOne() {
        repeat(3) { policy.nextDelay(RecoverableFailure.NETWORK) }
        assertNull(policy.nextDelay(RecoverableFailure.NETWORK))

        policy.onPlaying()

        assertNotNull(policy.nextDelay(RecoverableFailure.NETWORK))
    }

    @Test
    fun anotherVideoStartsAfresh() {
        repeat(2) { policy.nextDelay(RecoverableFailure.EXPIRED_URLS) }

        policy.onNewVideo()

        assertNotNull(policy.nextDelay(RecoverableFailure.EXPIRED_URLS))
    }
}
