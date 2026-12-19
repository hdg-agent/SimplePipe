package com.hdg.simplepipe.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimestampsTest {
    @Test
    fun readsTheTimeOfALinkToTheSameVideo() {
        assertEquals(123L, timestampSeconds("https://www.youtube.com/watch?v=abc&t=123s", VIDEO))
        assertEquals(123L, timestampSeconds("https://www.youtube.com/watch?v=abc&t=123", VIDEO))
        assertEquals(3_723L, timestampSeconds("https://m.youtube.com/watch?t=1h2m3s&v=abc", VIDEO))
        assertEquals(90L, timestampSeconds("https://youtube.com/watch?v=abc&t=1m30s", VIDEO))
    }

    @Test
    fun ignoresOtherLinks() {
        assertNull(timestampSeconds("https://www.youtube.com/watch?v=other&t=10s", VIDEO))
        assertNull(timestampSeconds("https://www.youtube.com/watch?v=abc", VIDEO))
        assertNull(timestampSeconds("https://example.com/watch?v=abc&t=10s", VIDEO))
        assertNull(timestampSeconds("https://www.youtube.com/watch?v=abc&t=soon", VIDEO))
        assertNull(timestampSeconds("not a url", VIDEO))
        assertNull(timestampSeconds("https://www.youtube.com/watch?v=abc&t=%zz", VIDEO))
    }

    private companion object {
        const val VIDEO = "https://www.youtube.com/watch?v=abc"
    }
}
