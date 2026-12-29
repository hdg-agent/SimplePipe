package com.hdg.simplepipe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.hdg.simplepipe.R
import com.hdg.simplepipe.core.data.DownloadRepository
import com.hdg.simplepipe.core.data.model.DownloadState
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.model.VideoItem
import com.hdg.simplepipe.core.player.PlayerConnection
import com.hdg.simplepipe.core.ui.LocalLinkOpener
import com.hdg.simplepipe.core.ui.LocalTopBarActions
import com.hdg.simplepipe.core.ui.LocalVideoDownloads
import com.hdg.simplepipe.core.ui.LocalVideoPlayback
import com.hdg.simplepipe.core.ui.TopBarActionsHolder
import com.hdg.simplepipe.core.ui.VideoDownloads
import com.hdg.simplepipe.core.ui.VideoPlayback
import com.hdg.simplepipe.crash.CrashReportDialog
import com.hdg.simplepipe.feature.channel.ChannelScreen
import com.hdg.simplepipe.feature.feed.FeedScreen
import com.hdg.simplepipe.feature.library.DownloadsScreen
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
import com.hdg.simplepipe.links.LinkRouter
import com.hdg.simplepipe.navigation.ChannelRoute
import com.hdg.simplepipe.navigation.DownloadsRoute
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
import com.hdg.simplepipe.navigation.YouTubeVerificationRoute
import com.hdg.simplepipe.navigation.currentTopLevel
import com.hdg.simplepipe.navigation.selectTopLevel
import com.hdg.simplepipe.verification.RateLimitPrompt
import com.hdg.simplepipe.verification.YouTubeVerificationScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.hdg.simplepipe.core.ui.R as UiR

/**
 * Application shell: top app bar, mini player, navigation bar and the Navigation 3 back stack.
 * The player screen goes full screen in landscape and in picture-in-picture: it then gets the
 * whole window, camera cutout included, and keeps its own controls clear of it.
 *
 * [incomingLink] is a link from another app; [onIncomingLinkConsume] runs once it is opened.
 * Links tapped in the app go through the same [LinkRouter].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimplePipeApp(
    modifier: Modifier = Modifier,
    incomingLink: String? = null,
    onIncomingLinkConsume: () -> Unit = {},
    playerConnection: PlayerConnection = koinInject(),
    youtube: YouTubeRepository = koinInject(),
    downloadRepository: DownloadRepository = koinInject(),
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
    val topBarActions = remember { TopBarActionsHolder() }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val downloadAdded = stringResource(R.string.download_added)
    val downloads =
        remember(downloadRepository, snackbar, scope, downloadAdded) {
            AppVideoDownloads(downloadRepository, scope) { snackbar.showSnackbar(downloadAdded) }
        }
    val linkRouter =
        remember(context, youtube, playback, snackbar, scope) {
            LinkRouter(
                context = context,
                youtube = youtube,
                playback = playback,
                navigate = { route -> backStack.add(route) },
                snackbar = snackbar,
                scope = scope,
            )
        }
    val currentOnIncomingLinkConsume by rememberUpdatedState(onIncomingLinkConsume)
    LaunchedEffect(incomingLink) {
        incomingLink?.let {
            linkRouter.openIncoming(it)
            currentOnIncomingLinkConsume()
        }
    }
    CrashReportDialog()
    val openVerification = {
        if (backStack.lastOrNull() != YouTubeVerificationRoute) backStack.add(YouTubeVerificationRoute)
        Unit
    }
    RateLimitPrompt(snackbar = snackbar, onVerify = openVerification)

    CompositionLocalProvider(
        LocalVideoPlayback provides playback,
        LocalVideoDownloads provides downloads,
        LocalTopBarActions provides topBarActions,
        LocalLinkOpener provides linkRouter,
    ) {
        Scaffold(
            modifier = modifier,
            // The default insets include the camera cutout, which would leave a bar beside the video.
            contentWindowInsets =
                if (isFullScreenPlayer) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
            snackbarHost = { SnackbarHost(snackbar) },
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
                            topBarActions.actions?.invoke(this)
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
                        CompactNavigationBar(
                            selected = currentTopLevel,
                            onSelect = { backStack.selectTopLevel(it) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            if (linkRouter.isResolving) {
                // A shared video is being read before it plays.
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(innerPadding).zIndex(1f))
            }
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.padding(innerPadding),
                onBack = { backStack.removeLastOrNull() },
                entryDecorators =
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        // Each screen gets its own ViewModels, cleared when it leaves the back stack.
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                entryProvider =
                    entryProvider {
                        val openChannel: (String) -> Unit = { url -> backStack.add(ChannelRoute(url)) }
                        val openPlaylist: (String) -> Unit = { url -> backStack.add(PlaylistRoute(url)) }
                        entry<FeedRoute> {
                            Opaque {
                                FeedScreen(
                                    onOpenSubscriptions = {
                                        backStack.selectTopLevel(
                                            TopLevelDestination.Subscriptions,
                                        )
                                    },
                                    onOpenChannel = openChannel,
                                )
                            }
                        }
                        entry<SubscriptionsRoute> { Opaque { SubscriptionsScreen(onOpenChannel = openChannel) } }
                        entry<SearchRoute> {
                            Opaque {
                                SearchScreen(
                                    onBack = { backStack.removeLastOrNull() },
                                    onOpenChannel = openChannel,
                                    onOpenPlaylist = openPlaylist,
                                )
                            }
                        }
                        entry<ChannelRoute> { route -> Opaque { ChannelScreen(url = route.url) } }
                        entry<PlaylistRoute> { route ->
                            Opaque { PlaylistScreen(url = route.url, onOpenChannel = openChannel) }
                        }
                        entry<LibraryRoute> {
                            Opaque {
                                LibraryScreen(
                                    onOpenHistory = { backStack.add(HistoryRoute) },
                                    onOpenDownloads = { backStack.add(DownloadsRoute) },
                                    onOpenLocalPlaylist = { id -> backStack.add(LocalPlaylistRoute(id)) },
                                    onOpenPlaylist = openPlaylist,
                                )
                            }
                        }
                        entry<HistoryRoute> { Opaque { HistoryScreen(onOpenChannel = openChannel) } }
                        entry<DownloadsRoute> { Opaque { DownloadsScreen() } }
                        entry<LocalPlaylistRoute> { route ->
                            Opaque { LocalPlaylistScreen(id = route.id, onOpenChannel = openChannel) }
                        }
                        entry<PlayerRoute> {
                            Opaque {
                                PlayerScreen(onOpenChannel = openChannel, onMinimize = { backStack.removeLastOrNull() })
                            }
                        }
                        entry<SettingsRoute> {
                            Opaque { SettingsScreen(onOpenYouTubeVerification = openVerification) }
                        }
                        entry<YouTubeVerificationRoute> {
                            Opaque { YouTubeVerificationScreen(onDone = { backStack.removeLastOrNull() }) }
                        }
                    },
            )
        }
    }
}

/**
 * Paints the screen's background behind [content]: during the predictive back gesture the
 * previous screen is drawn underneath, and must not show through rows without a background.
 */
@Composable
private fun Opaque(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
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
        DownloadsRoute -> R.string.destination_downloads
        YouTubeVerificationRoute -> R.string.destination_verification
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
        startPositionMs: Long?,
    ) {
        openPlayer()
        scope.launch { connection.play(queue, startIndex, startPositionMs) }
    }

    override fun playNext(video: VideoItem) {
        scope.launch { connection.playNext(video) }
    }

    override fun enqueue(video: VideoItem) {
        scope.launch { connection.enqueue(video) }
    }
}

/** Queues downloads, and tells where to find them with [onAdded]. */
private class AppVideoDownloads(
    private val repository: DownloadRepository,
    private val scope: CoroutineScope,
    private val onAdded: suspend () -> Unit,
) : VideoDownloads {
    override fun observeState(url: String): Flow<DownloadState?> = repository.observeState(url)

    override fun download(video: VideoItem) {
        scope.launch {
            repository.download(video)
            onAdded()
        }
    }
}
