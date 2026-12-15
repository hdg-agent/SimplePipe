package com.hdg.simplepipe.core.player

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import com.hdg.simplepipe.core.data.settings.languageMatches

/**
 * Follows the subtitle language of the settings: the player shows subtitles in that language,
 * or none when it is null. When the language changes while a video plays without a track in
 * it, the video is loaded again so that its translation is added (see [SubtitleSources]), at
 * the same position. Runs on the player's application thread.
 */
internal class SubtitleLanguagePreference(
    private val player: Player,
) {
    private var applied = false

    fun update(language: String?) {
        player.trackSelectionParameters = player.trackSelectionParameters.withSubtitleLanguage(language)
        val first = !applied
        applied = true
        if (first || language == null || player.currentTracks.hasSubtitlesIn(language)) return
        reloadCurrentItem()
    }

    private fun reloadCurrentItem() {
        val item = player.currentMediaItem ?: return
        if (player.currentTracks.isEmpty) return
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        // The deferred source cannot update an item in place: replacing it resolves it again.
        player.replaceMediaItem(index, item)
        player.seekTo(index, position)
    }
}

/** Shows subtitles in [language] by default, or none when null; choices made in the player are reset. */
internal fun TrackSelectionParameters.withSubtitleLanguage(language: String?): TrackSelectionParameters =
    buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, language == null)
        .setPreferredTextLanguage(language)
        .build()

private fun Tracks.hasSubtitlesIn(language: String): Boolean =
    groups.any { group ->
        group.type == C.TRACK_TYPE_TEXT &&
            (0 until group.length).any { index ->
                group.getTrackFormat(index).language?.let { languageMatches(it, language) } == true
            }
    }
