package com.hdg.simplepipe.core.player

import androidx.media3.common.C
import androidx.media3.common.TrackSelectionParameters

/**
 * Plays the video at [height], or lets the player adapt when null. Both size bounds are set, so
 * the player keeps to that height in whichever container offers it.
 */
fun TrackSelectionParameters.withVideoHeight(height: Int?): TrackSelectionParameters =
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
fun TrackSelectionParameters.videoHeight(): Int? =
    maxVideoHeight.takeIf {
        it != Int.MAX_VALUE &&
            it == minVideoHeight
    }
