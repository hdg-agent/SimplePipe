package com.hdg.simplepipe.core.extractor.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerificationCookiesTest {
    private val cookies = VerificationCookies()

    @Test
    fun keepsYouTubeCookiesAndIgnoresUnrelatedOnes() {
        cookies.addHeader("NID=1; AEC=2")
        assertNull(cookies.header())

        cookies.addHeader("VISITOR_INFO1_LIVE=v; YSC=y")

        assertEquals("VISITOR_INFO1_LIVE=v; YSC=y", cookies.header())
        assertFalse(cookies.hasExemption)
    }

    @Test
    fun readsTheExemptionFromTheRedirectUrl() {
        cookies.addFromUrl(
            "https://www.youtube.com/watch?v=abc&google_abuse=" +
                "GOOGLE_ABUSE_EXEMPTION%3DID%3Dxyz%3ATM%3D1%3AC%3Dr%3AIP%3D1.2.3.4-%3AS%3Dq%3B+path%3D%2F%3B+domain%3Dgoogle.com",
        )

        assertTrue(cookies.hasExemption)
        assertEquals("GOOGLE_ABUSE_EXEMPTION=ID=xyz:TM=1:C=r:IP=1.2.3.4-:S=q", cookies.header())
    }

    @Test
    fun laterValuesReplaceEarlierOnes() {
        cookies.addHeader("VISITOR_INFO1_LIVE=old")
        cookies.addHeader("VISITOR_INFO1_LIVE=new")

        assertEquals("VISITOR_INFO1_LIVE=new", cookies.header())
    }

    @Test
    fun urlsWithoutExemptionAddNothing() {
        cookies.addFromUrl("https://www.youtube.com/")
        cookies.addFromUrl(null)
        cookies.addFromUrl("not a url")

        assertNull(cookies.header())
    }
}
