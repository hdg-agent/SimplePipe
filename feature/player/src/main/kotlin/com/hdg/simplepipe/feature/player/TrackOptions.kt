package com.hdg.simplepipe.feature.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import java.util.Locale

/** An audio language the video offers. */
internal data class AudioLanguage(
    val tag: String,
    val label: String,
)

/** Video heights the device can play, highest first: the quality menu. */
internal fun Tracks.videoHeights(): List<Int> =
    groups
        .filter { it.type == C.TRACK_TYPE_VIDEO }
        .flatMap { group ->
            (0 until group.length).filter(group::isTrackSupported).map { group.getTrackFormat(it).height }
        }.filter { it > 0 }
        .distinct()
        .sortedDescending()

/** Height of the video being played, or null before a track is selected. */
internal fun Tracks.playingHeight(): Int? = selectedFormat(C.TRACK_TYPE_VIDEO)?.height?.takeIf { it > 0 }

/** Audio languages of the video, original first; empty when there is only one. */
internal fun Tracks.audioLanguages(displayLocale: Locale = Locale.getDefault()): List<AudioLanguage> {
    val languages =
        groups
            .filter { it.type == C.TRACK_TYPE_AUDIO }
            .flatMap { group -> (0 until group.length).filter(group::isTrackSupported).map(group::getTrackFormat) }
            .filter { it.language != null }
            .sortedByDescending { it.roleFlags and C.ROLE_FLAG_MAIN != 0 }
            .distinctBy { it.language }
            .map { AudioLanguage(checkNotNull(it.language), it.displayLabel(displayLocale)) }
    return if (languages.size > 1) languages else emptyList()
}

/** Language of the audio being played. */
internal fun Tracks.playingLanguage(): String? = selectedFormat(C.TRACK_TYPE_AUDIO)?.language

/**
 * Plays the video at [height], or lets the player adapt when null. Both size bounds are set, so
 * the player keeps to that height in whichever container offers it.
 */
internal fun TrackSelectionParameters.withVideoHeight(height: Int?): TrackSelectionParameters =
    buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        .apply {
            if (height == null) {
                clearVideoSizeConstraints()
                setMinVideoSize(0, 0)
            } else {
                setMaxVideoSize(Int.MAX_VALUE, height)
                setMinVideoSize(0, height)
            }
        }.build()

/** The chosen height, or null in automatic mode. */
internal fun TrackSelectionParameters.videoHeight(): Int? =
    maxVideoHeight.takeIf {
        it != Int.MAX_VALUE &&
            it == minVideoHeight
    }

internal fun TrackSelectionParameters.withAudioLanguage(tag: String?): TrackSelectionParameters =
    buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        .setPreferredAudioLanguage(tag)
        .build()

/** Loads no video at all, e.g. while the app plays in the background. */
internal fun TrackSelectionParameters.withVideoDisabled(disabled: Boolean): TrackSelectionParameters =
    buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disabled).build()

private fun Tracks.selectedFormat(type: Int): Format? =
    groups
        .filter { it.type == type && it.isSelected }
        .firstNotNullOfOrNull { group ->
            (0 until group.length).firstOrNull(group::isTrackSelected)?.let(group::getTrackFormat)
        }

private fun Format.displayLabel(displayLocale: Locale): String =
    label?.takeIf(String::isNotBlank)
        ?: Locale
            .forLanguageTag(
                checkNotNull(language),
            ).getDisplayName(displayLocale)
            .ifBlank { checkNotNull(language) }
