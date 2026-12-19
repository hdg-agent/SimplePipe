package com.hdg.simplepipe.core.extractor.internal

import com.hdg.simplepipe.core.extractor.model.ExtractionException
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.AccountTerminatedException
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import java.io.IOException
import java.util.concurrent.CancellationException

class ErrorsTest {
    @Test
    fun mapsSpecificReasonsBeforeTheirParentClasses() {
        assertMapsTo<ExtractionException.BlockedByYouTube>(ReCaptchaException("captcha", "https://youtube.com"))
        assertMapsTo<ExtractionException.BlockedByYouTube>(SignInConfirmNotBotException("bot"))
        assertMapsTo<ExtractionException.AgeRestricted>(AgeRestrictedContentException("age"))
        assertMapsTo<ExtractionException.NotInCountry>(GeographicRestrictionException("geo"))
        assertMapsTo<ExtractionException.PaidOrMembersOnly>(PaidContentException("paid"))
        assertMapsTo<ExtractionException.Unavailable>(PrivateContentException("private"))
        assertMapsTo<ExtractionException.Unavailable>(AccountTerminatedException("terminated"))
        assertMapsTo<ExtractionException.Parsing>(ParsingException("changed"))
        assertMapsTo<ExtractionException.Network>(IOException("offline"))
    }

    @Test
    fun letsCancellationAndJvmErrorsThrough() {
        val cancellation = CancellationException()
        val error = OutOfMemoryError()

        assertSame(cancellation, cancellation.toExtractionException())
        assertSame(error, error.toExtractionException())
    }

    @Test
    fun reportsUnexpectedResponsesAsParsingFailures() {
        // What NewPipe Extractor throws when YouTube changes a response it reads.
        assertMapsTo<ExtractionException.Parsing>(NullPointerException("missing field"))
        assertMapsTo<ExtractionException.Parsing>(IndexOutOfBoundsException("empty array"))
        assertMapsTo<ExtractionException.Parsing>(ClassCastException("unexpected type"))
    }

    private inline fun <reified T : ExtractionException> assertMapsTo(error: Throwable) {
        val mapped = error.toExtractionException()
        assertTrue("$error mapped to $mapped", mapped is T)
        assertSame(error, mapped.cause)
    }
}
