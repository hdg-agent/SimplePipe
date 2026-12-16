package com.hdg.simplepipe.core.player

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.hdg.simplepipe.core.data.PlaybackRepository
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.extractor.YouTubeRepository
import com.hdg.simplepipe.core.extractor.network.YouTubeStreamingInterceptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.koin.android.ext.android.inject

/**
 * Plays videos in the background and exposes the player to the app's screens, the system media
 * controls, the notification, headsets and Android Auto through a [MediaSession].
 *
 * Queue entries only carry the video URL (see [toMediaItem]); streams are extracted when an
 * entry is about to play ([DeferredMediaSource]).
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val youtube: YouTubeRepository by inject()
    private val playbackRepository: PlaybackRepository by inject()
    private val httpClient: OkHttpClient by inject()
    private val settings: SettingsRepository by inject()
    private val mediaCache: Cache by inject()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaSession? = null
    private var tracker: PlaybackTracker? = null

    /**
     * Pauses when the app goes to the background (no activity visible, picture-in-picture
     * included) if the user turned background playback off.
     */
    private val backgroundObserver =
        object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                scope.launch { if (!settings.current().backgroundPlayback) session?.player?.pause() }
            }
        }

    override fun onCreate() {
        super.onCreate()
        val player = buildPlayer()
        val tracker = PlaybackTracker(player, playbackRepository, scope)
        player.addListener(tracker)
        player.addListener(ExpiredStreamRetry(player))
        player.addListener(ErrorLogger)
        val capper = VideoHeightCapper(player)
        player.addListener(capper)
        scope.launch { videoHeightCap(this@PlaybackService, settings).collect(capper::update) }
        val defaults = PlaybackDefaults(player, settings, scope)
        player.addListener(defaults)
        defaults.restore()
        val subtitles = SubtitleLanguagePreference(player)
        scope.launch {
            settings.settings
                .map { it.subtitleLanguage }
                .distinctUntilChanged()
                .collect(subtitles::update)
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(backgroundObserver)
        this.tracker = tracker
        session =
            MediaSession
                .Builder(this, player)
                .setCallback(SessionCallback)
                .apply { launchIntent()?.let(::setSessionActivity) }
                .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiping the app away stops a paused player; a playing one goes on in the background. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            tracker?.saveNow()
            stopSelf()
        }
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(backgroundObserver)
        tracker?.saveNow()
        session?.run {
            player.release()
            release()
        }
        session = null
        tracker = null
        scope.cancel()
        super.onDestroy()
    }

    private fun buildPlayer(): ExoPlayer {
        val client =
            httpClient
                .newBuilder()
                .addNetworkInterceptor(YouTubeStreamingInterceptor())
                .build()
        val dataSourceFactory =
            MediaCacheDataSourceFactory(mediaCache, DefaultDataSource.Factory(this, OkHttpDataSource.Factory(client)))
        val resolver =
            YouTubeSourceResolver(youtube, dataSourceFactory, Dispatchers.Default) {
                settings.current().subtitleLanguage
            }
        return ExoPlayer
            .Builder(this)
            .setMediaSourceFactory(DeferredMediaSource.Factory(scope, resolver::resolve))
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                // handleAudioFocus
                true,
            ).setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()
    }

    private fun launchIntent(): PendingIntent? =
        packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            PendingIntent.getActivity(
                this,
                0,
                intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

    /**
     * Controllers send entries without a URI (Media3 strips it when crossing the session); the
     * URI is set back to the media id so that the player accepts them.
     */
    private object SessionCallback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(
                mediaItems.map { it.buildUpon().setUri(it.mediaId).build() }.toMutableList(),
            )
    }

    /**
     * Stream URLs expire a few hours after extraction: when YouTube answers 403, the current
     * entry is extracted again and resumes where it stopped. Once per entry, to avoid loops.
     */
    private class ExpiredStreamRetry(
        private val player: ExoPlayer,
    ) : Player.Listener {
        private var retriedMediaId: String? = null

        override fun onPlayerError(error: PlaybackException) {
            val cause = error.cause
            val expired = cause is HttpDataSource.InvalidResponseCodeException && cause.responseCode == HTTP_FORBIDDEN
            val item = player.currentMediaItem ?: return
            if (!expired || retriedMediaId == item.mediaId) return
            retriedMediaId = item.mediaId
            val index = player.currentMediaItemIndex
            val positionMs = player.currentPosition
            // A new MediaItem instance makes the player create, hence resolve, a new source.
            player.replaceMediaItem(index, item.buildUpon().build())
            player.seekTo(index, positionMs)
            player.prepare()
        }

        override fun onMediaItemTransition(
            mediaItem: MediaItem?,
            reason: Int,
        ) {
            if (mediaItem?.mediaId != retriedMediaId) retriedMediaId = null
        }

        private companion object {
            const val HTTP_FORBIDDEN = 403
        }
    }

    /** Full stack traces in logcat (`adb logcat -s SimplePipe`): screens only get messages. */
    private object ErrorLogger : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            Log.w(LOG_TAG, "Playback failed: ${error.errorCodeName}", error)
        }
    }

    private companion object {
        const val SEEK_INCREMENT_MS = 10_000L
        const val LOG_TAG = "SimplePipe"
    }
}
