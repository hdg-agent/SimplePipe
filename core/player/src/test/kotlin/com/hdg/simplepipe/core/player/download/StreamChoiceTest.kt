package com.hdg.simplepipe.core.player.download

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class StreamChoiceTest {
    @Test
    fun theBestQualityUpToTheLimitIsChosen() {
        val formats = listOf(video("360", 640, 360), video("720", 1280, 720), video("1080", 1920, 1080))

        assertEquals("720", chooseVideo(formats, maxHeight = 720)?.id)
        assertEquals("360", chooseVideo(formats, maxHeight = 480)?.id)
        assertEquals("1080", chooseVideo(formats, maxHeight = null)?.id)
    }

    @Test
    fun theLowestQualityIsChosenWhenAllAreAboveTheLimit() {
        val formats = listOf(video("1080", 1920, 1080), video("720", 1280, 720))

        assertEquals("720", chooseVideo(formats, maxHeight = 480)?.id)
        assertNull(chooseVideo(emptyList(), maxHeight = 480))
    }

    @Test
    fun aVerticalVideoCountsByItsWidth() {
        val formats = listOf(video("480", 480, 854), video("720", 720, 1280), video("1080", 1080, 1920))

        assertEquals("720", chooseVideo(formats, maxHeight = 720)?.id)
    }

    @Test
    fun h264IsPreferredThenVp9() {
        val av1 = video("av1", 1280, 720, "av01.0.05M.08")
        val vp9 = video("vp9", 1280, 720, "vp9")
        val h264 = video("h264", 1280, 720, "avc1.4d401f")

        assertEquals("h264", chooseVideo(listOf(av1, vp9, h264), maxHeight = 720)?.id)
        assertEquals("vp9", chooseVideo(listOf(av1, vp9), maxHeight = 720)?.id)
    }

    @Test
    fun theOriginalAudioIsPreferredThenAacThenTheBitrate() {
        val dub = audio("dub", "mp4a.40.2", bitrate = 256_000, roleFlags = C.ROLE_FLAG_DUB)
        val opus = audio("opus", "opus", bitrate = 160_000)
        val low = audio("low", "mp4a.40.5", bitrate = 48_000)
        val high = audio("high", "mp4a.40.2", bitrate = 128_000)

        assertEquals("high", chooseAudio(listOf(dub, opus, low, high))?.id)
        assertEquals("opus", chooseAudio(listOf(dub, opus))?.id)
        assertNull(chooseAudio(emptyList()))
    }

    private fun video(
        id: String,
        width: Int,
        height: Int,
        codecs: String = "avc1.4d401f",
    ): Format =
        Format
            .Builder()
            .setId(id)
            .setWidth(width)
            .setHeight(height)
            .setCodecs(codecs)
            .build()

    private fun audio(
        id: String,
        codecs: String,
        bitrate: Int,
        roleFlags: Int = C.ROLE_FLAG_MAIN,
    ): Format =
        Format
            .Builder()
            .setId(id)
            .setCodecs(codecs)
            .setAverageBitrate(bitrate)
            .setRoleFlags(roleFlags)
            .build()
}
