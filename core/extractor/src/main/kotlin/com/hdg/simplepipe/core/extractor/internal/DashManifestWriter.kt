package com.hdg.simplepipe.core.extractor.internal

import java.util.Locale

/**
 * One adaptive stream (audio only or video only) served as a single file that the player reads
 * with HTTP range requests.
 *
 * @property initRange bytes of the initialization segment (`moov` or WebM header).
 * @property indexRange bytes of the segment index (`sidx` or WebM cues).
 */
internal data class AdaptiveStream(
    val id: String,
    val url: String,
    val mimeType: String,
    val codecs: String,
    val bitrate: Int,
    val initRange: LongRange,
    val indexRange: LongRange,
    val video: Video? = null,
    val audio: Audio? = null,
) {
    data class Video(
        val width: Int,
        val height: Int,
        val fps: Int,
    )

    /**
     * @property trackId identifies one audio track among several languages; null when the video
     *   has a single track.
     * @property role DASH role: `main`, `dub`, `description` or `alternate`.
     */
    data class Audio(
        val sampleRate: Int,
        val channels: Int,
        val trackId: String?,
        val languageTag: String?,
        val label: String?,
        val role: String,
    )
}

/**
 * Writes a static DASH manifest (MPD) that describes all [streams] of one video, so that the
 * player can switch quality and audio language within a single source.
 *
 * NewPipe writes one manifest per stream (`YoutubeProgressiveDashManifestCreator`); this writer
 * follows the same layout (`SegmentBase` with index and initialization ranges) but groups the
 * representations into adaptation sets: one per video container and one per audio container
 * and track. Media3 only switches adaptively between representations of the same set.
 */
internal object DashManifestWriter {
    fun write(
        durationMs: Long,
        streams: List<AdaptiveStream>,
    ): String {
        require(durationMs > 0) { "The duration must be known, got $durationMs ms" }
        val xml = StringBuilder(XML_CAPACITY)
        xml.append("""<?xml version="1.0" encoding="UTF-8"?>""")
        xml.append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" profiles="urn:mpeg:dash:profile:full:2011"""")
        xml.append(""" type="static" minBufferTime="PT1.500S"""")
        xml.append(""" mediaPresentationDuration="${String.format(Locale.ROOT, "PT%.3fS", durationMs / 1000.0)}">""")
        xml.append("<Period>")
        adaptationSets(streams).forEachIndexed { index, set -> xml.appendAdaptationSet(index, set) }
        xml.append("</Period></MPD>")
        return xml.toString()
    }

    private fun adaptationSets(streams: List<AdaptiveStream>): List<List<AdaptiveStream>> {
        val (videos, audios) = streams.partition { it.video != null }
        return videos.groupBy { it.mimeType }.values.toList() +
            audios.groupBy { it.mimeType to it.audio?.trackId }.values.toList()
    }

    private fun StringBuilder.appendAdaptationSet(
        id: Int,
        streams: List<AdaptiveStream>,
    ) {
        val first = streams.first()
        val audio = first.audio
        append("<AdaptationSet")
        attribute("id", id.toString())
        attribute("contentType", if (first.video != null) "video" else "audio")
        attribute("mimeType", first.mimeType)
        attribute("subsegmentAlignment", "true")
        audio?.languageTag?.let { attribute("lang", it) }
        append('>')
        if (audio != null) {
            append("<Role")
            attribute("schemeIdUri", "urn:mpeg:dash:role:2011")
            attribute("value", audio.role)
            append("/>")
            audio.label?.let { append("<Label>").append(it.escaped()).append("</Label>") }
        }
        streams.sortedBy { it.bitrate }.forEach { appendRepresentation(it) }
        append("</AdaptationSet>")
    }

    private fun StringBuilder.appendRepresentation(stream: AdaptiveStream) {
        append("<Representation")
        attribute("id", stream.id)
        attribute("codecs", stream.codecs)
        attribute("bandwidth", stream.bitrate.toString())
        stream.video?.let { video ->
            if (video.width > 0) attribute("width", video.width.toString())
            if (video.height > 0) attribute("height", video.height.toString())
            if (video.fps > 0) attribute("frameRate", video.fps.toString())
        }
        stream.audio?.let { audio ->
            if (audio.sampleRate > 0) attribute("audioSamplingRate", audio.sampleRate.toString())
        }
        attribute("startWithSAP", "1")
        append('>')
        stream.audio?.takeIf { it.channels > 0 }?.let { audio ->
            append("<AudioChannelConfiguration")
            attribute("schemeIdUri", "urn:mpeg:dash:23003:3:audio_channel_configuration:2011")
            attribute("value", audio.channels.toString())
            append("/>")
        }
        append("<BaseURL>").append(stream.url.escaped()).append("</BaseURL>")
        append("<SegmentBase")
        attribute("indexRange", stream.indexRange.asByteRange())
        append("><Initialization")
        attribute("range", stream.initRange.asByteRange())
        append("/></SegmentBase></Representation>")
    }

    private fun StringBuilder.attribute(
        name: String,
        value: String,
    ) {
        append(' ')
            .append(name)
            .append("=\"")
            .append(value.escaped())
            .append('"')
    }

    private fun LongRange.asByteRange(): String = "$first-$last"

    private fun String.escaped(): String =
        buildString(length) {
            for (char in this@escaped) {
                when (char) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> append(char)
                }
            }
        }

    private const val XML_CAPACITY = 16 * 1024
}
