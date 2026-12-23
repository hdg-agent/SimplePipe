package com.hdg.simplepipe.core.extractor.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * What SimplePipe's YouTube requests share between them: the cookies that prove a captcha was
 * solved, and whether YouTube is rate limiting the app (HTTP 429).
 *
 * YouTube answers 429 with a redirect to a captcha page (`google.com/sorry`). A browser on the
 * same IP solves it once and gets a `GOOGLE_ABUSE_EXEMPTION` cookie; SimplePipe does the same in
 * a web view and sends the cookies it got with every YouTube request ([verificationCookies]).
 *
 * After a 429, more requests only make the block last: the session [isCoolingDown] for a while,
 * which background work honours. The pause doubles on each 429 in a row, up to [maxCooldown],
 * and ends on the first successful request or once a captcha is solved.
 *
 * @param initialCookies cookies saved by an earlier run.
 * @param onCookiesChange called to persist the cookies, or to forget them (null).
 */
class YouTubeSession(
    initialCookies: String? = null,
    private val onCookiesChange: (String?) -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
    private val baseCooldown: Duration = 2.minutes,
    private val maxCooldown: Duration = 60.minutes,
) {
    /** Why YouTube blocked the app, and where to prove that the user is not a bot. */
    data class Block(
        /** The page to open in a web view: YouTube redirects it to its captcha. */
        val verificationUrl: String,
        val blockedAt: Long,
        val until: Long,
        /** 429 responses in a row, this one included. */
        val strikes: Int,
    )

    @Volatile
    var verificationCookies: String? = initialCookies?.takeIf(String::isNotBlank)
        private set

    private val state = MutableStateFlow<Block?>(null)

    /** The current block, or null when the last YouTube request succeeded. */
    val block: StateFlow<Block?> = state.asStateFlow()

    /** Whether a 429 was received less than its cooldown ago, with no success since. */
    fun isCoolingDown(): Boolean = state.value?.let { clock() < it.until } ?: false

    /**
     * Records a 429 for [url]. [retryAfter] is YouTube's `Retry-After`, when it sent one: the
     * pause lasts at least that long.
     *
     * [seen] is the [block] in force when the request started. When it changed meanwhile, a
     * request sent at the same time already recorded this rate limit: it counts once.
     */
    fun onRateLimited(
        url: String,
        retryAfter: Duration? = null,
        seen: Block? = block.value,
    ) {
        state.update { previous ->
            if (previous != null && previous != seen) return@update previous
            val strikes = (previous?.strikes ?: 0) + 1
            val backoff = (baseCooldown * (1 shl (strikes - 1).coerceAtMost(MAX_SHIFT))).coerceAtMost(maxCooldown)
            val cooldown = maxOf(backoff, retryAfter ?: Duration.ZERO)
            val now = clock()
            Block(verificationUrl = url, blockedAt = now, until = now + cooldown.inWholeMilliseconds, strikes = strikes)
        }
    }

    /**
     * A YouTube request succeeded: the block that was in force when it started ([seen]) is over.
     * An answer to a request sent before the block says nothing about it.
     */
    fun onSuccess(seen: Block? = block.value) {
        if (seen != null) state.compareAndSet(seen, null)
    }

    /**
     * Stores the cookies of a check in a browser, merged into the ones kept so far (a new value
     * replaces an old one of the same name), and ends the block so that the user can retry.
     */
    fun onVerified(cookies: String) {
        val merged =
            VerificationCookies()
                .apply {
                    addHeader(verificationCookies)
                    addHeader(cookies)
                }.header() ?: return
        verificationCookies = merged
        onCookiesChange(merged)
        state.value = null
    }

    /** Forgets the cookies of a solved captcha, for instance once they no longer help. */
    fun clearVerification() {
        verificationCookies = null
        onCookiesChange(null)
    }

    companion object {
        /**
         * The user agent of SimplePipe's YouTube requests. A web view that solves a captcha for
         * them must use it too: Google ties the exemption to the browser that earned it.
         */
        const val USER_AGENT = OkHttpDownloader.USER_AGENT

        /** 2^5 × the base cooldown already exceeds any sensible maximum. */
        private const val MAX_SHIFT = 5
    }
}
