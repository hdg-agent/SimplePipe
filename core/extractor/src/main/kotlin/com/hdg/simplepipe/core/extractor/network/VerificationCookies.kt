package com.hdg.simplepipe.core.extractor.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Gathers, from the web view where the user solves YouTube's captcha, the cookies that prove it
 * was solved. Adapted from NewPipe's `ReCaptchaActivity` (GPL-3.0-or-later, NewPipe
 * contributors).
 *
 * Google puts its exemption in a `GOOGLE_ABUSE_EXEMPTION` cookie, which it sometimes passes in
 * the `google_abuse` parameter of the URL it redirects to. YouTube's own cookies (visitor
 * identity…) are kept along with it, as a browser would send them. Cookies are merged by name:
 * the last value seen wins.
 */
class VerificationCookies {
    private val cookies = LinkedHashMap<String, String>()

    /** Adds the cookies of a `Cookie` header value (`a=1; b=2`), as `CookieManager` gives them. */
    fun addHeader(header: String?) {
        if (header.isNullOrBlank()) return
        val parsed =
            header
                .split(';')
                .map(String::trim)
                .filter { '=' in it }
                .associate { it.substringBefore('=') to it.substringAfter('=') }
        if (parsed.keys.none { it in MARKERS }) return
        cookies.putAll(parsed)
    }

    /** Adds the exemption that [url] may carry in its `google_abuse` parameter. */
    fun addFromUrl(url: String?) {
        val exemption = url?.toHttpUrlOrNull()?.queryParameter(GOOGLE_ABUSE_PARAMETER) ?: return
        // "GOOGLE_ABUSE_EXEMPTION=ID=…; path=/; domain=google.com; expires=…"
        addHeader(exemption.substringBefore(';'))
    }

    /** Whether the exemption cookie was found: the captcha was solved. */
    val hasExemption: Boolean get() = EXEMPTION in cookies

    /** The cookies found, as a `Cookie` header value, or null when none was found. */
    fun header(): String? = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }.ifEmpty { null }

    private companion object {
        const val GOOGLE_ABUSE_PARAMETER = "google_abuse"
        const val EXEMPTION = "GOOGLE_ABUSE_EXEMPTION"

        /** Cookies that tell a YouTube or Google session apart from unrelated ones. */
        val MARKERS = setOf(EXEMPTION, "VISITOR_INFO1_LIVE", "s_gl", "goojf")
    }
}
