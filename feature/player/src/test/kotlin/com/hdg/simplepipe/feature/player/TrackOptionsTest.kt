package com.hdg.simplepipe.feature.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class TrackOptionsTest {
    private val tracks =
        Tracks(
            listOf(
                group(video(1080), video(720), video(360), selected = 1),
                group(video(720, MimeTypes.VIDEO_VP9), video(240, MimeTypes.VIDEO_VP9)),
                group(audio("en", C.ROLE_FLAG_MAIN, label = "English original"), selected = 0),
                group(audio("fr", C.ROLE_FLAG_DUB)),
                group(audio("en", C.ROLE_FLAG_MAIN, mimeType = MimeTypes.AUDIO_OPUS)),
            ),
        )

    @Test
    fun qualitiesAreTheDistinctHeightsHighestFirst() {
        assertEquals(listOf(1080, 720, 360, 240), tracks.videoHeights())
        assertEquals(720, tracks.playingHeight())
    }

    @Test
    fun audioLanguagesListTheOriginalFirstOncePerLanguage() {
        val languages = tracks.audioLanguages(Locale.ENGLISH)

        assertEquals(listOf("en", "fr"), languages.map { it.tag })
        assertEquals("English original", languages[0].label)
        assertEquals("French", languages[1].label)
        assertEquals("en", tracks.playingLanguage())
    }

    @Test
    fun aSingleLanguageOffersNoChoice() {
        val single = Tracks(listOf(group(audio("en", C.ROLE_FLAG_MAIN), selected = 0)))

        assertTrue(single.audioLanguages().isEmpty())
    }

    @Test
    fun qualityChoiceBoundsTheHeightAndAutoClearsIt() {
        val fixed = TrackSelectionParameters.DEFAULT.withVideoHeight(720)
        assertEquals(720, fixed.videoHeight())
        assertEquals(720, fixed.maxVideoHeight)
        assertEquals(720, fixed.minVideoHeight)

        val auto = fixed.withVideoHeight(null)
        assertNull(auto.videoHeight())
        assertEquals(Int.MAX_VALUE, auto.maxVideoHeight)
        assertEquals(0, auto.minVideoHeight)
    }

    @Test
    fun videoCanBeDisabledAndAudioLanguagePreferred() {
        val parameters =
            TrackSelectionParameters.DEFAULT
                .withVideoDisabled(true)
                .withAudioLanguage("fr")

        assertTrue(C.TRACK_TYPE_VIDEO in parameters.disabledTrackTypes)
        assertEquals(listOf("fr"), parameters.preferredAudioLanguages)
        assertTrue(C.TRACK_TYPE_VIDEO !in parameters.withVideoDisabled(false).disabledTrackTypes)
    }

    private fun video(
        height: Int,
        mimeType: String = MimeTypes.VIDEO_H264,
    ) = Format
        .Builder()
        .setSampleMimeType(mimeType)
        .setHeight(height)
        .setWidth(height * 16 / 9)
        .build()

    private fun audio(
        language: String,
        roleFlags: Int,
        label: String? = null,
        mimeType: String = MimeTypes.AUDIO_AAC,
    ) = Format
        .Builder()
        .setSampleMimeType(mimeType)
        .setLanguage(language)
        .setRoleFlags(roleFlags)
        .setLabel(label)
        .build()

    /** A group whose tracks are all supported, with the track at [selected] playing. */
    private fun group(
        vararg formats: Format,
        selected: Int? = null,
    ): Tracks.Group {
        val trackGroup = TrackGroup(*formats)
        return Tracks.Group(
            trackGroup,
            false,
            IntArray(formats.size) { C.FORMAT_HANDLED },
            BooleanArray(formats.size) { it == selected },
        )
    }
}
