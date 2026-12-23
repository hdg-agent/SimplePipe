package androidx.media3.exoplayer.source

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi

/**
 * Lets a source that holds a single track of a known [format] be prepared without loading
 * anything: its data is only requested once the track is selected.
 *
 * `DefaultMediaSourceFactory` does this for the subtitles of a `MediaItem`, but Media3 keeps the
 * method package-private, and that factory cannot be used here: SimplePipe's DASH sources are
 * built from a manifest object, not from a URI. Hence this file's package (ADR 0018). If an
 * update of Media3 renames the method, this fails to compile; it cannot fail silently.
 */
@OptIn(UnstableApi::class)
internal fun ProgressiveMediaSource.Factory.loadSingleTrackWhenSelected(
    trackId: Int,
    format: Format,
): ProgressiveMediaSource.Factory = enableLazyLoadingWithSingleTrack(trackId, format)
