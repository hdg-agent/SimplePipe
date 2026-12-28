package com.hdg.simplepipe.core.player.download

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi

/**
 * The video stream to download: the best quality up to [maxHeight] (null for no limit), or the
 * lowest one when all are above. For one quality, the codec most devices decode in hardware is
 * preferred: a downloaded video cannot switch to another stream if it plays badly.
 */
@OptIn(UnstableApi::class)
internal fun chooseVideo(
    formats: List<Format>,
    maxHeight: Int?,
): Format? {
    val allowed = formats.filter { maxHeight == null || it.quality <= maxHeight }
    val quality = allowed.maxOfOrNull { it.quality } ?: formats.minOfOrNull { it.quality }
    return formats
        .filter { it.quality == quality }
        .sortedWith(compareBy({ it.codecRank() }, { -it.bitrate }))
        .firstOrNull()
}

/** The audio stream to download: the original language rather than a dub, in AAC if possible. */
@OptIn(UnstableApi::class)
internal fun chooseAudio(formats: List<Format>): Format? =
    formats
        .sortedWith(
            compareBy(
                { (it.roleFlags and C.ROLE_FLAG_MAIN) == 0 },
                { it.codecs?.startsWith("mp4a") != true },
                { -it.bitrate },
            ),
        ).firstOrNull()

/** The "p" of a quality: the smaller side, since a vertical video is 1080 × 1920 in 1080p. */
internal val Format.quality: Int
    get() = if (width > 0 && height > 0) minOf(width, height) else height

@OptIn(UnstableApi::class)
private fun Format.codecRank(): Int =
    when (MimeTypes.getVideoMediaMimeType(codecs)) {
        MimeTypes.VIDEO_H264 -> 0
        MimeTypes.VIDEO_VP9 -> 1
        else -> 2
    }
