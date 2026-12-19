package com.hdg.simplepipe.core.extractor.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.brotli.BrotliInterceptor
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

/**
 * Runs NewPipe Extractor's HTTP requests with OkHttp.
 *
 * Adapted from NewPipe's `DownloaderImpl` (GPL-3.0-or-later, NewPipe contributors): same
 * desktop user agent, brotli and gzip support, HTTP 429 reported as a captcha request, and the
 * cookies of a solved captcha sent to YouTube.
 *
 * To be rate limited less (ADR 0017):
 * - each 429 is recorded in [session], which pauses background work;
 * - visitor identities are reused ([VisitorDataCache]) rather than requested for every video.
 */
internal class OkHttpDownloader(
    client: OkHttpClient,
    private val session: YouTubeSession = YouTubeSession(),
    private val visitorData: VisitorDataCache = VisitorDataCache(),
) : Downloader() {
    private val client =
        client
            .newBuilder()
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(BrotliInterceptor)
            .build()

    override fun execute(request: Request): Response {
        visitorData.cached(request)?.let { return it }
        val builder =
            okhttp3.Request
                .Builder()
                .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
                .url(request.url())
                .header("User-Agent", USER_AGENT)
        request.headers().forEach { (name, values) ->
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }
        val isYouTube = isYouTubeHost(request.url())
        if (isYouTube) {
            session.verificationCookies?.let { cookies ->
                // The extractor sends its consent cookie in the same header.
                val own = request.headers()[COOKIE].orEmpty()
                builder.header(COOKIE, (own + cookies).joinToString("; "))
            }
        }

        client.newCall(builder.build()).execute().use { response ->
            if (response.code == HTTP_TOO_MANY_REQUESTS) {
                if (isYouTube) {
                    // The identities in use are the ones YouTube just limited.
                    visitorData.clear()
                    session.onRateLimited(
                        url = verificationUrl(request),
                        retryAfter =
                            response
                                .header(RETRY_AFTER)
                                ?.trim()
                                ?.toLongOrNull()
                                ?.seconds,
                    )
                }
                throw ReCaptchaException("reCaptcha challenge requested", request.url())
            }
            if (isYouTube && response.isSuccessful) session.onSuccess()
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                response.body.string(),
                response.request.url.toString(),
            ).also { visitorData.store(request, it) }
        }
    }

    companion object {
        /** A current desktop Firefox, as NewPipe uses: YouTube serves its desktop pages to it. */
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:153.0) Gecko/20100101 Firefox/153.0"
        private const val READ_TIMEOUT_SECONDS = 30L
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val COOKIE = "Cookie"
        private const val RETRY_AFTER = "Retry-After"
        private const val YOUTUBE_HOME = "https://www.youtube.com/"

        internal fun isYouTubeHost(url: String): Boolean {
            val host = url.toHttpUrlOrNull()?.host ?: return false
            return YOUTUBE_DOMAINS.any { host == it || host.endsWith(".$it") }
        }

        /**
         * A page that shows YouTube's captcha when opened in a browser: the blocked page itself
         * when it is one, else YouTube's home. API calls (`/youtubei/`) are POSTs a browser
         * cannot replay, and `pbj=1` turns a page into JSON.
         */
        internal fun verificationUrl(request: Request): String {
            val url = request.url().toHttpUrlOrNull() ?: return YOUTUBE_HOME
            val isPage =
                request.httpMethod() == "GET" &&
                    url.host == "www.youtube.com" &&
                    !url.encodedPath.startsWith("/youtubei/")
            return if (isPage) {
                url
                    .newBuilder()
                    .removeAllQueryParameters("pbj")
                    .build()
                    .toString()
            } else {
                YOUTUBE_HOME
            }
        }

        private val YOUTUBE_DOMAINS = listOf("youtube.com", "google.com", "googleapis.com")
    }
}
