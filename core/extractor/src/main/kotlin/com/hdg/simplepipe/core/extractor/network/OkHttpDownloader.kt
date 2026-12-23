package com.hdg.simplepipe.core.extractor.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.brotli.BrotliInterceptor
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.HttpResponseException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.random.Random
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
 *
 * Passing failures (a dropped connection, a 5xx answer) are tried again up to [MAX_RETRIES]
 * times (ADR 0018): every request only reads, POSTs included. A 429, a missing connection and a
 * timeout are not: trying again would prolong the block, or the wait.
 */
internal class OkHttpDownloader(
    client: OkHttpClient,
    private val session: YouTubeSession = YouTubeSession(),
    private val visitorData: VisitorDataCache = VisitorDataCache(),
    private val sleep: (Long) -> Unit = Thread::sleep,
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

        val block = session.block.value
        executeWithRetries(builder.build()).use { response ->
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
                        seen = block,
                    )
                }
                throw ReCaptchaException("reCaptcha challenge requested", request.url())
            }
            if (response.isSuccessful && response.request.url.host in RATE_LIMITED_HOSTS) session.onSuccess(block)
            // Reported as such, else the extractor would try to read the error page as YouTube's.
            if (response.code in SERVER_ERRORS) {
                throw HttpResponseException("HTTP ${response.code} for ${request.url()}")
            }
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                response.body.string(),
                response.request.url.toString(),
            ).also { visitorData.store(request, it) }
        }
    }

    private fun executeWithRetries(request: okhttp3.Request): okhttp3.Response {
        var retries = 0
        while (true) {
            try {
                val response = client.newCall(request).execute()
                if (response.code !in SERVER_ERRORS || retries >= MAX_RETRIES) return response
                response.close()
            } catch (exception: IOException) {
                // InterruptedIOException: a timeout, or a caller that no longer wants the answer.
                val isFinal = exception is InterruptedIOException || exception is UnknownHostException
                if (isFinal || retries >= MAX_RETRIES) throw exception
            }
            retries++
            pause(RETRY_DELAY_MILLIS * retries + Random.nextLong(RETRY_JITTER_MILLIS))
        }
    }

    private fun pause(millis: Long) {
        try {
            sleep(millis)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Interrupted between two attempts")
        }
    }

    companion object {
        internal const val MAX_RETRIES = 2
        private const val RETRY_DELAY_MILLIS = 500L
        private const val RETRY_JITTER_MILLIS = 250L
        private val SERVER_ERRORS = 500..599

        /**
         * Hosts whose answers tell whether YouTube still blocks the app. Search suggestions come
         * from another one, which keeps answering during a block.
         */
        private val RATE_LIMITED_HOSTS = setOf("www.youtube.com", "youtubei.googleapis.com")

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
