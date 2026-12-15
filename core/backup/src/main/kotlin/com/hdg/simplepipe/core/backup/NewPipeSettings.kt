package com.hdg.simplepipe.core.backup

/**
 * The NewPipe settings that have a SimplePipe equivalent, read from the `preferences.json` of
 * a NewPipe backup (ADR 0003). Each value is null when the backup does not hold it or holds a
 * value SimplePipe does not know; applying the settings leaves those unchanged.
 */
data class NewPipeSettings(
    val theme: Theme? = null,
    /** NewPipe's default resolution, applied on unmetered networks. */
    val maxVideoHeight: VideoHeightLimit? = null,
    /** NewPipe's "limit resolution when using mobile data". */
    val maxVideoHeightOnMobileData: VideoHeightLimit? = null,
    val watchHistory: Boolean? = null,
    val searchHistory: Boolean? = null,
    val resumePlayback: Boolean? = null,
    /** What NewPipe does when the user leaves the player ("minimize on app switch"). */
    val onLeavePlayer: LeaveAction? = null,
) {
    val isEmpty: Boolean get() = this == NewPipeSettings()

    enum class Theme {
        SYSTEM,
        LIGHT,

        /** NewPipe's dark and black themes. */
        DARK,
    }

    sealed interface VideoHeightLimit {
        data object None : VideoHeightLimit

        data class Max(
            val height: Int,
        ) : VideoHeightLimit
    }

    enum class LeaveAction {
        STOP,
        BACKGROUND,

        /** NewPipe's popup player, whose equivalent is picture-in-picture. */
        PICTURE_IN_PICTURE,
    }
}
