package com.hdg.simplepipe.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.hdg.simplepipe.R
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.player.PlayerConnection
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.VideoPlayback
import com.hdg.simplepipe.feature.channel.ChannelScreen
import com.hdg.simplepipe.feature.feed.FeedScreen
import com.hdg.simplepipe.feature.library.HistoryScreen
import com.hdg.simplepipe.feature.library.LibraryScreen
import com.hdg.simplepipe.feature.library.LocalPlaylistScreen
import com.hdg.simplepipe.feature.player.MiniPlayer
import com.hdg.simplepipe.feature.player.PlayerScreen
import com.hdg.simplepipe.feature.player.rememberIsInPictureInPicture
import com.hdg.simplepipe.feature.playlist.PlaylistScreen
import com.hdg.simplepipe.feature.search.SearchScreen
import com.hdg.simplepipe.feature.settings.SettingsScreen
import com.hdg.simplepipe.feature.subscriptions.SubscriptionsScreen
import com.hdg.simplepipe.navigation.ChannelRoute
import com.hdg.simplepipe.navigation.FeedRoute
import com.hdg.simplepipe.navigation.HistoryRoute
import com.hdg.simplepipe.navigation.LibraryRoute
import com.hdg.simplepipe.navigation.LocalPlaylistRoute
import com.hdg.simplepipe.navigation.PlayerRoute
import com.hdg.simplepipe.navigation.PlaylistRoute
import com.hdg.simplepipe.navigation.SearchRoute
import com.hdg.simplepipe.navigation.SettingsRoute
import com.hdg.simplepipe.navigation.StartRoute
import com.hdg.simplepipe.navigation.SubscriptionsRoute
import com.hdg.simplepipe.navigation.TopLevelDestination
import com.hdg.simplepipe.navigation.currentTopLevel
import com.hdg.simplepipe.navigation.selectTopLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.hdg.simplepipe.core.ui.R as UiR

/**
 * Application shell: top app bar, mini player, navigation bar and the Navigation 3 back stack.
 * The player screen goes full screen in landscape and in picture-in-picture.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimplePipeApp(
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection = koinInject(),
) {
    val backStack = rememberNavBackStack(StartRoute)
    val currentKey: NavKey? = backStack.lastOrNull()
    val currentTopLevel = backStack.currentTopLevel()
    val isTopLevel = currentKey == currentTopLevel?.route
    val isPlayer = currentKey == PlayerRoute
    val isInPictureInPicture = rememberIsInPictureInPicture()
    val windowSize = LocalWindowInfo.current.containerSize
    val isFullScreenPlayer = isPlayer && (isInPictureInPicture || windowSize.width > windowSize.height)
    // The search screen puts its own back button in its search field, in place of the app bar.
    val showTopBar = !isFullScreenPlayer && currentKey != SearchRoute
    val openPlayer = {
        // The player appears once in the back stack, on top.
        backStack.remove(PlayerRoute)
        backStack.add(PlayerRoute)
        Unit
    }
    val scope = rememberCoroutineScope()
    val playback = remember(playerConnection, scope) { AppVideoPlayback(playerConnection, scope, openPlayer) }

    CompositionLocalProvider(LocalVideoPlayback provides playback) {
        Scaffold(
            modifier = modifier,
            topBar = {
                if (showTopBar) {
                    TopAppBar(
                        title = { Text(stringResource(titleFor(currentKey))) },
                        navigationIcon = {
                            if (!isTopLevel) {
                                IconButton(onClick = { backStack.removeLastOrNull() }) {
                                    Icon(
                                        painter = painterResource(UiR.drawable.ic_arrow_back),
                                        contentDescription = stringResource(R.string.action_back),
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isTopLevel) {
                                IconButton(onClick = { backStack.add(SearchRoute) }) {
                                    Icon(
                                        painter = painterResource(UiR.drawable.ic_search),
                                        contentDescription = stringResource(R.string.destination_search),
                                    )
                                }
                                IconButton(onClick = { backStack.add(SettingsRoute) }) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_settings),
                                        contentDescription = stringResource(R.string.destination_settings),
                                    )
                                }
                            }
                        },
                    )
                }
            },
            bottomBar = {
                Column {
                    if (!isPlayer && !isInPictureInPicture) MiniPlayer(onOpen = openPlayer)
                    if (isTopLevel) {
                        NavigationBar {
                            TopLevelDestination.entries.forEach { destination ->
                                NavigationBarItem(
                                    selected = destination == currentTopLevel,
                                    onClick = { backStack.selectTopLevel(destination) },
                                    icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                                    label = { Text(stringResource(destination.label)) },
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.padding(innerPadding),
                onBack = { backStack.removeLastOrNull() },
                entryProvider =
                    entryProvider {
                        val openChannel: (String) -> Unit = { url -> backStack.add(ChannelRoute(url)) }
                        val openPlaylist: (String) -> Unit = { url -> backStack.add(PlaylistRoute(url)) }
                        entry<FeedRoute> {
                            FeedScreen(
                                onOpenSubscriptions = { backStack.selectTopLevel(TopLevelDestination.Subscriptions) },
                                onOpenChannel = openChannel,
                            )
                        }
                        entry<SubscriptionsRoute> { SubscriptionsScreen(onOpenChannel = openChannel) }
                        entry<SearchRoute> {
                            SearchScreen(
                                onBack = { backStack.removeLastOrNull() },
                                onOpenChannel = openChannel,
                                onOpenPlaylist = openPlaylist,
                            )
                        }
                        entry<ChannelRoute> { route -> ChannelScreen(url = route.url) }
                        entry<PlaylistRoute> { route -> PlaylistScreen(url = route.url, onOpenChannel = openChannel) }
                        entry<LibraryRoute> {
                            LibraryScreen(
                                onOpenHistory = { backStack.add(HistoryRoute) },
                                onOpenLocalPlaylist = { id -> backStack.add(LocalPlaylistRoute(id)) },
                                onOpenPlaylist = openPlaylist,
                            )
                        }
                        entry<HistoryRoute> { HistoryScreen(onOpenChannel = openChannel) }
                        entry<LocalPlaylistRoute> { route ->
                            LocalPlaylistScreen(id = route.id, onOpenChannel = openChannel)
                        }
                        entry<PlayerRoute> {
                            PlayerScreen(onOpenChannel = openChannel, onMinimize = { backStack.removeLastOrNull() })
                        }
                        entry<SettingsRoute> { SettingsScreen() }
                    },
            )
        }
    }
}

private fun titleFor(key: NavKey?): Int =
    when (key) {
        SubscriptionsRoute -> R.string.destination_subscriptions
        LibraryRoute -> R.string.destination_library
        SettingsRoute -> R.string.destination_settings
        SearchRoute -> R.string.destination_search
        is ChannelRoute -> R.string.destination_channel
        is PlaylistRoute, is LocalPlaylistRoute -> R.string.destination_playlist
        HistoryRoute -> R.string.destination_history
        PlayerRoute -> R.string.destination_player
        else -> R.string.destination_feed
    }

/** Plays through the playback service and opens the player screen. */
private class AppVideoPlayback(
    private val connection: PlayerConnection,
    private val scope: CoroutineScope,
    private val openPlayer: () -> Unit,
) : VideoPlayback {
    override fun play(
        queue: List<VideoItem>,
        startIndex: Int,
    ) {
        openPlayer()
        scope.launch { connection.play(queue, startIndex) }
    }

    override fun playNext(video: VideoItem) {
        scope.launch { connection.playNext(video) }
    }

    override fun enqueue(video: VideoItem) {
        scope.launch { connection.enqueue(video) }
    }
}
