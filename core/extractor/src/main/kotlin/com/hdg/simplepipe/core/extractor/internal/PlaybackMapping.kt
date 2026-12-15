package com.hdg.simplepipe.core.extractor.internal

import com.hdg.simplepipe.core.extractor.model.Playback
import com.hdg.simplepipe.core.extractor.model.PlaybackSource
import com.hdg.simplepipe.core.extractor.model.SubtitleTrack
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.SubtitlesStream
import org.schabi.newpipe.extractor.stream.VideoStream

/**
 * Chooses how to play a video:
 * 1. live streams use their HLS playlist;
 * 2. other videos use a DASH manifest written from their adaptive streams, the only way to get
 *    every quality with separate audio;
 * 3. then YouTube's HLS playlist, for videos whose streams cannot be described that way;
 * 4. then the best file holding both audio and video.
 */
internal fun StreamInfo.toPlayback(): Playback {
    val isLive = streamType == StreamType.LIVE_STREAM || streamType == StreamType.AUDIO_LIVE_STREAM
    val hls = hlsUrl?.takeIf(String::isNotBlank)
    val source =
        when {
            isLive -> {
                hls?.let { PlaybackSource.Hls(it, isLive = true) }
            }

            else -> {
                dashSource()
                    ?: hls?.let { PlaybackSource.Hls(it, isLive = false) }
                    ?: progressiveSource()
            }
        }
    return Playback(
        source = source,
        subtitles = if (isLive) emptyList() else subtitles.orEmpty().mapNotNull { it.toSubtitleTrack() },
        // The extractor records why it left streams out (for instance a URL it could not
        // decode) instead of failing: keep the reasons for the error report.
        problems = errors.orEmpty().take(MAX_PROBLEMS).map { "${it.javaClass.simpleName}: ${it.message}" },
    )
}

private fun StreamInfo.dashSource(): PlaybackSource.Dash? {
    val videos = videoOnlyStreams.orEmpty().mapNotNull { it.toAdaptiveStream() }
    val audios = audioStreams.orEmpty().filterNot { it.itagItem?.isDrc == true }.mapNotNull { it.toAdaptiveStream() }
    // A manifest without audio would play silently: let the other sources try instead.
    if (audios.isEmpty()) return null
    val durationMs =
        (videoOnlyStreams.orEmpty() + audioStreams.orEmpty())
            .firstNotNullOfOrNull { stream -> stream.itagItem?.approxDurationMs?.takeIf { it > 0 } }
            ?: duration.takeIf { it > 0 }?.times(MILLIS_PER_SECOND)
            ?: return null
    return PlaybackSource.Dash(DashManifestWriter.write(durationMs, videos + audios))
}

private fun StreamInfo.progressiveSource(): PlaybackSource.Progressive? =
    videoStreams
        .orEmpty()
        .filter { !it.isVideoOnly && it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
        .maxByOrNull { it.height }
        ?.let { stream -> PlaybackSource.Progressive(stream.content, stream.format?.mimeType ?: "video/mp4") }

/** Streams that can be described by a `SegmentBase` representation; others return null. */
private fun Stream.adaptiveBase(): AdaptiveBase? {
    val itag = itagItem ?: return null
    val mimeType = itag.mediaFormat?.mimeType?.takeIf(String::isNotBlank) ?: return null
    val codecs = itag.codec?.takeIf(String::isNotBlank) ?: return null
    val usable =
        isUrl &&
            deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
            itag.bitrate > 0 &&
            itag.initStart >= 0 &&
            itag.initEnd > itag.initStart &&
            itag.indexStart > itag.initEnd &&
            itag.indexEnd > itag.indexStart
    if (!usable) return null
    return AdaptiveBase(
        mimeType = mimeType,
        codecs = codecs,
        bitrate = itag.bitrate,
        initRange = itag.initStart.toLong()..itag.initEnd.toLong(),
        indexRange = itag.indexStart.toLong()..itag.indexEnd.toLong(),
    )
}

private class AdaptiveBase(
    val mimeType: String,
    val codecs: String,
    val bitrate: Int,
    val initRange: LongRange,
    val indexRange: LongRange,
)

private fun VideoStream.toAdaptiveStream(): AdaptiveStream? {
    val base = adaptiveBase() ?: return null
    return AdaptiveStream(
        id = itag.toString(),
        url = content,
        mimeType = base.mimeType,
        codecs = base.codecs,
        bitrate = base.bitrate,
        initRange = base.initRange,
        indexRange = base.indexRange,
        video = AdaptiveStream.Video(width = width, height = height, fps = fps),
    )
}

private fun AudioStream.toAdaptiveStream(): AdaptiveStream? {
    val base = adaptiveBase() ?: return null
    val trackId = audioTrackId?.takeIf(String::isNotBlank)
    return AdaptiveStream(
        // An itag is shared by every language of a multi-language video.
        id = if (trackId == null) itag.toString() else "$itag-$trackId",
        url = content,
        mimeType = base.mimeType,
        codecs = base.codecs,
        bitrate = base.bitrate,
        initRange = base.initRange,
        indexRange = base.indexRange,
        audio =
            AdaptiveStream.Audio(
                sampleRate = itagItem?.sampleRate ?: 0,
                channels = itagItem?.audioChannels ?: 0,
                trackId = trackId,
                languageTag = audioLocale?.toLanguageTag()?.takeUnless { it == "und" },
                label = audioTrackName?.takeIf(String::isNotBlank),
                role = audioTrackType.dashRole(),
            ),
    )
}

/** DASH roles as NewPipe writes them; secondary tracks have no dedicated role. */
private fun AudioTrackType?.dashRole(): String =
    when (this) {
        null, AudioTrackType.ORIGINAL -> "main"
        AudioTrackType.DUBBED -> "dub"
        AudioTrackType.DESCRIPTIVE -> "description"
        AudioTrackType.SECONDARY -> "alternate"
    }

private fun SubtitlesStream.toSubtitleTrack(): SubtitleTrack? {
    val mimeType = format?.mimeType ?: return null
    if (!isUrl || content.isNullOrBlank()) return null
    return SubtitleTrack(
        url = content,
        mimeType = mimeType,
        languageTag = languageTag,
        label = displayLanguageName,
        isAutoGenerated = isAutoGenerated,
    )
}

private const val MILLIS_PER_SECOND = 1000L
private const val MAX_PROBLEMS = 5
