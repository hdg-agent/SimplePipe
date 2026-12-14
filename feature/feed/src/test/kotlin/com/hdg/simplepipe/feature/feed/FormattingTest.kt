package com.hdg.simplepipe.feature.feed

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {
    @Test
    fun shortDurationsHaveMinutesAndSeconds() {
        assertEquals("0:07", formatDuration(7))
        assertEquals("4:05", formatDuration(245))
        assertEquals("59:59", formatDuration(3_599))
    }

    @Test
    fun longDurationsHaveHours() {
        assertEquals("1:00:00", formatDuration(3_600))
        assertEquals("12:03:09", formatDuration(43_389))
    }
}
