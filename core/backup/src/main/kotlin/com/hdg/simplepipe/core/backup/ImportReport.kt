package com.hdg.simplepipe.core.backup

/** What an import did, category by category, to show the user and to log. */
data class ImportReport(
    val subscriptions: Count = Count(),
    val videos: Count = Count(),
    val watchedVideos: Int = 0,
    val historyEntries: Int = 0,
    val playlists: Count = Count(),
    val playlistItemsSkipped: Int = 0,
    val remotePlaylists: Count = Count(),
    val subscriptionGroups: Count = Count(),
    val searches: Count = Count(),
    /** Settings found in a backup zip, for the user to apply or not; null when none. */
    val settings: NewPipeSettings? = null,
) {
    /**
     * @property imported items added to SimplePipe.
     * @property alreadyPresent items SimplePipe already had, left unchanged.
     * @property skippedOtherServices items from a service other than YouTube, not imported.
     */
    data class Count(
        val imported: Int = 0,
        val alreadyPresent: Int = 0,
        val skippedOtherServices: Int = 0,
    )
}
