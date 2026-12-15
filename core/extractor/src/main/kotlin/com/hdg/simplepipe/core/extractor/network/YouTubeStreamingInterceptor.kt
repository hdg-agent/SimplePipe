package com.hdg.simplepipe.core.extractor.network

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.util.concurrent.atomic.AtomicLong

/**
 * Makes media requests to YouTube's servers (`*.googlevideo.com`) look like those of the client
 * that extracted the stream URLs. Without this, YouTube throttles or rejects them.
 *
 * Mirrors NewPipe's `YoutubeHttpDataSource` (GPL-3.0-or-later, NewPipe contributors):
 * - requests are POSTs with the body `x\0`, as YouTube's own clients send;
 * - the user agent is the one of the client that extracted the URL (visionOS), else a desktop
 *   browser;
 * - stream file requests (`/videoplayback?…`) carry a request number `rn`, unless the URL already
 *   has one.
 *
 * Range requests keep the `Range` header: SimplePipe only reads whole files described by
 * `SegmentBase` manifests, for which NewPipe also uses the header.
 *
 * Install it with `OkHttpClient.Builder.addNetworkInterceptor`, so that requests that follow a
 * redirect are rewritten too.
 */
class YouTubeStreamingInterceptor : Interceptor {
    private val requestNumber = AtomicLong()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.host.endsWith(GOOGLEVIDEO_HOST)) return chain.proceed(request)
        return chain.proceed(rewrite(request))
    }

    internal fun rewrite(request: Request): Request {
        val url = request.url
        val newUrl =
            if (url.encodedPath == VIDEOPLAYBACK_PATH && url.queryParameter(REQUEST_NUMBER) == null) {
                url
                    .newBuilder()
                    .addQueryParameter(REQUEST_NUMBER, requestNumber.getAndIncrement().toString())
                    .build()
            } else {
                url
            }
        val userAgent =
            if (YoutubeParsingHelper.isVisionOsStreamingUrl(url.toString())) {
                YoutubeParsingHelper.getVisionOsUserAgent(null)
            } else {
                OkHttpDownloader.USER_AGENT
            }
        val builder =
            request
                .newBuilder()
                .url(newUrl)
                .header(USER_AGENT, userAgent)
        if (request.method == GET) {
            // Set by hand: in a network interceptor, OkHttp has already computed the headers
            // of the original GET, which has no body.
            builder.post(POST_BODY.toRequestBody()).header(CONTENT_LENGTH, POST_BODY.size.toString())
        }
        return builder.build()
    }

    private companion object {
        const val GOOGLEVIDEO_HOST = "googlevideo.com"
        const val VIDEOPLAYBACK_PATH = "/videoplayback"
        const val REQUEST_NUMBER = "rn"
        const val USER_AGENT = "User-Agent"
        const val CONTENT_LENGTH = "Content-Length"
        const val GET = "GET"

        /** Body of YouTube clients' media requests (protobuf field 15 set to 0). */
        val POST_BODY = byteArrayOf(0x78, 0)
    }
}
