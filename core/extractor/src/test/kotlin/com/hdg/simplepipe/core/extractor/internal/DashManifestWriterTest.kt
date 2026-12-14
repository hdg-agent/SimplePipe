package com.hdg.simplepipe.core.extractor.internal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

class DashManifestWriterTest {
    @Test
    fun groupsRepresentationsByContainerAndAudioTrack() {
        val manifest =
            DashManifestWriter.write(
                durationMs = 212_345,
                streams =
                    listOf(
                        video("299", "video/mp4", "avc1.64002A", 1080),
                        video("298", "video/mp4", "avc1.4D4020", 720),
                        video("248", "video/webm", "vp9", 1080),
                        audio("140-en.4", "audio/mp4", trackId = "en.4", language = "en", role = "main"),
                        audio("140-fr.3", "audio/mp4", trackId = "fr.3", language = "fr", role = "dub"),
                        audio("251-en.4", "audio/webm", trackId = "en.4", language = "en", role = "main"),
                    ),
            )

        val mpd = parse(manifest)
        assertEquals("PT212.345S", mpd.getAttribute("mediaPresentationDuration"))
        assertEquals("static", mpd.getAttribute("type"))
        val sets = mpd.elements("AdaptationSet")
        assertEquals(
            listOf("video/mp4", "video/webm", "audio/mp4", "audio/mp4", "audio/webm"),
            sets.map { it.getAttribute("mimeType") },
        )
        assertEquals(listOf("0", "1", "2", "3", "4"), sets.map { it.getAttribute("id") })
        // Representations are sorted by bitrate inside a set.
        assertEquals(listOf("298", "299"), sets[0].elements("Representation").map { it.getAttribute("id") })
        assertEquals(listOf("", "", "en", "fr", "en"), sets.map { it.getAttribute("lang") })
        assertEquals("dub", sets[3].elements("Role").single().getAttribute("value"))
        assertEquals("French", sets[3].elements("Label").single().textContent)
    }

    @Test
    fun describesEachStreamWithItsByteRanges() {
        val manifest =
            DashManifestWriter.write(
                durationMs = 1_000,
                streams = listOf(video("299", "video/mp4", "avc1.64002A", 1080), audio("140", "audio/mp4")),
            )

        val representations = parse(manifest).elements("Representation")
        val video = representations.first { it.getAttribute("id") == "299" }
        assertEquals("1920", video.getAttribute("width"))
        assertEquals("1080", video.getAttribute("height"))
        assertEquals("30", video.getAttribute("frameRate"))
        assertEquals("avc1.64002A", video.getAttribute("codecs"))
        // The ampersands of the query string survive the round trip.
        assertEquals(
            "https://rr1.googlevideo.com/videoplayback?itag=299&c=VISIONOS",
            video.elements("BaseURL").single().textContent,
        )
        val segmentBase = video.elements("SegmentBase").single()
        assertEquals("741-1500", segmentBase.getAttribute("indexRange"))
        assertEquals("0-740", segmentBase.elements("Initialization").single().getAttribute("range"))

        val audio = representations.first { it.getAttribute("id") == "140" }
        assertEquals("44100", audio.getAttribute("audioSamplingRate"))
        assertEquals("2", audio.elements("AudioChannelConfiguration").single().getAttribute("value"))
    }

    @Test
    fun rejectsAnUnknownDuration() {
        assertThrows(IllegalArgumentException::class.java) {
            DashManifestWriter.write(durationMs = 0, streams = listOf(audio("140", "audio/mp4")))
        }
    }

    private fun video(
        id: String,
        mimeType: String,
        codecs: String,
        height: Int,
    ) = AdaptiveStream(
        id = id,
        url = "https://rr1.googlevideo.com/videoplayback?itag=$id&c=VISIONOS",
        mimeType = mimeType,
        codecs = codecs,
        bitrate = height * 1_000,
        initRange = 0L..740L,
        indexRange = 741L..1500L,
        video = AdaptiveStream.Video(width = height * 16 / 9, height = height, fps = 30),
    )

    private fun audio(
        id: String,
        mimeType: String,
        trackId: String? = null,
        language: String? = null,
        role: String = "main",
    ) = AdaptiveStream(
        id = id,
        url = "https://rr1.googlevideo.com/videoplayback?itag=$id",
        mimeType = mimeType,
        codecs = "mp4a.40.2",
        bitrate = 128_000,
        initRange = 0L..631L,
        indexRange = 632L..999L,
        audio =
            AdaptiveStream.Audio(
                sampleRate = 44_100,
                channels = 2,
                trackId = trackId,
                languageTag = language,
                label = if (language == "fr") "French" else null,
                role = role,
            ),
    )

    private fun parse(manifest: String): Element =
        DocumentBuilderFactory
            .newInstance()
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(manifest.toByteArray()))
            .documentElement

    private fun Element.elements(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }
}
