package com.hdg.simplepipe.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import com.hdg.simplepipe.R
import kotlinx.serialization.Serializable

@Serializable
data object FeedRoute : NavKey

@Serializable
data object SubscriptionsRoute : NavKey

@Serializable
data object LibraryRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

/** Destinations reachable from the navigation bar, in display order. */
enum class TopLevelDestination(
    val route: NavKey,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    Feed(FeedRoute, R.string.destination_feed, R.drawable.ic_feed),
    Subscriptions(SubscriptionsRoute, R.string.destination_subscriptions, R.drawable.ic_subscriptions),
    Library(LibraryRoute, R.string.destination_library, R.drawable.ic_library),
}

@Serializable
data object SearchRoute : NavKey

@Serializable
data class ChannelRoute(
    val url: String,
) : NavKey

/** A YouTube playlist, read from YouTube. */
@Serializable
data class PlaylistRoute(
    val url: String,
) : NavKey

@Serializable
data object HistoryRoute : NavKey

/** The videos saved on the device. */
@Serializable
data object DownloadsRoute : NavKey

/** The player: video, controls and queue. */
@Serializable
data object PlayerRoute : NavKey

/** A playlist stored on the device. */
@Serializable
data class LocalPlaylistRoute(
    val id: Long,
) : NavKey

/** A web view where the user proves to YouTube that they are not a bot (HTTP 429). */
@Serializable
data object YouTubeVerificationRoute : NavKey
