package com.hdg.simplepipe.core.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.hdg.simplepipe.core.extractor.model.ExtractionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class RecoverableFailureTest {
    @Test
    fun refusedStreamUrlsAreExpired() {
        assertEquals(RecoverableFailure.EXPIRED_URLS, httpError(403).recoverableFailure())
        assertNull(httpError(404).recoverableFailure())
    }

    @Test
    fun lostConnectionsAreNetworkFailures() {
        val whilePlaying =
            PlaybackException("Source error", IOException(), PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        val whileExtracting = resolutionError(ExtractionException.Network(IOException("reset")))

        assertEquals(RecoverableFailure.NETWORK, whilePlaying.recoverableFailure())
        assertEquals(RecoverableFailure.NETWORK, whileExtracting.recoverableFailure())
    }

    @Test
    fun otherFailuresAreLeftToTheUser() {
        assertNull(resolutionError(ExtractionException.Unavailable(IOException())).recoverableFailure())
        assertNull(resolutionError(ExtractionException.BlockedByYouTube(IOException())).recoverableFailure())
    }

    private fun resolutionError(cause: ExtractionException) =
        PlaybackException("Source error", ResolutionException(cause), PlaybackException.ERROR_CODE_IO_UNSPECIFIED)

    private fun httpError(code: Int): PlaybackException {
        val dataSpec = DataSpec(Uri.parse("https://rr1---sn-abc.googlevideo.com/videoplayback"))
        val cause = HttpDataSource.InvalidResponseCodeException(code, null, null, emptyMap(), dataSpec, ByteArray(0))
        return PlaybackException("Source error", cause, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
    }
}
