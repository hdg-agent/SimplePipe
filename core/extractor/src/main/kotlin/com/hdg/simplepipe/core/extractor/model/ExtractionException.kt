package com.hdg.simplepipe.core.extractor.model

/** A YouTube request that failed, with the reason the UI needs to explain it. */
sealed class ExtractionException(
    message: String,
    cause: Throwable?,
) : Exception(message, cause) {
    /** No connection, timeout or unexpected HTTP failure. Retrying later may work. */
    class Network(
        cause: Throwable,
    ) : ExtractionException("Network error", cause)

    /** YouTube asks to solve a captcha or to sign in to confirm that the user is not a bot. */
    class BlockedByYouTube(
        cause: Throwable,
    ) : ExtractionException("Blocked by YouTube", cause)

    /** Deleted, private or terminated content. */
    class Unavailable(
        cause: Throwable,
    ) : ExtractionException("Content not available", cause)

    class AgeRestricted(
        cause: Throwable,
    ) : ExtractionException("Age-restricted content", cause)

    class NotInCountry(
        cause: Throwable,
    ) : ExtractionException("Content not available in this country", cause)

    /** Members-only or paid content. */
    class PaidOrMembersOnly(
        cause: Throwable,
    ) : ExtractionException("Paid or members-only content", cause)

    /** The URL is not a YouTube URL of the expected kind. */
    class UnsupportedUrl(
        val url: String,
        cause: Throwable? = null,
    ) : ExtractionException("Unsupported URL: $url", cause)

    /** YouTube changed its pages and NewPipe Extractor can no longer read them. */
    class Parsing(
        cause: Throwable,
    ) : ExtractionException("Could not read YouTube's response", cause)
}
