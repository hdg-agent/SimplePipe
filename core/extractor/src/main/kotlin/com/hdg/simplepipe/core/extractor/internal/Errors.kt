package com.hdg.simplepipe.core.extractor.internal

import com.hdg.simplepipe.core.extractor.model.ExtractionException
import org.schabi.newpipe.extractor.exceptions.AccountTerminatedException
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ContentNotSupportedException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.HttpResponseException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.exceptions.UnsupportedContentInCountryException
import org.schabi.newpipe.extractor.exceptions.YoutubeMusicPremiumContentException
import java.io.IOException
import java.util.concurrent.CancellationException
import org.schabi.newpipe.extractor.exceptions.ExtractionException as NewPipeExtractionException

/**
 * Translates NewPipe Extractor's exceptions; subclasses are matched before their parents.
 *
 * Any other runtime exception thrown while reading YouTube (a `NullPointerException`, an
 * `IndexOutOfBoundsException`…) means the extractor met a response it does not expect, usually
 * because YouTube changed it: it is reported as [ExtractionException.Parsing], with its cause,
 * instead of crashing the app. Cancellation and JVM errors (`OutOfMemoryError`…) go through.
 */
internal fun Throwable.toExtractionException(): Throwable =
    when (this) {
        // Matched first: java.util.concurrent.CancellationException is an IllegalStateException.
        is CancellationException, is ExtractionException -> {
            this
        }

        is ReCaptchaException, is SignInConfirmNotBotException -> {
            ExtractionException.BlockedByYouTube(this)
        }

        is AgeRestrictedContentException -> {
            ExtractionException.AgeRestricted(this)
        }

        is GeographicRestrictionException, is UnsupportedContentInCountryException -> {
            ExtractionException.NotInCountry(this)
        }

        is PaidContentException, is YoutubeMusicPremiumContentException -> {
            ExtractionException.PaidOrMembersOnly(this)
        }

        is AccountTerminatedException, is ContentNotAvailableException -> {
            ExtractionException.Unavailable(this)
        }

        is ContentNotSupportedException -> {
            ExtractionException.Parsing(this)
        }

        is HttpResponseException -> {
            ExtractionException.Network(this)
        }

        is NewPipeExtractionException -> {
            ExtractionException.Parsing(this)
        }

        is IOException -> {
            ExtractionException.Network(this)
        }

        is RuntimeException -> {
            ExtractionException.Parsing(this)
        }

        else -> {
            this
        }
    }
