package com.hdg.simplepipe.core.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.work.WorkManager
import com.hdg.simplepipe.core.data.DownloadScheduler
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.extractor.network.YouTubeStreamingInterceptor
import com.hdg.simplepipe.core.player.download.DownloadWorkScheduler
import com.hdg.simplepipe.core.player.download.DownloadWorker
import com.hdg.simplepipe.core.player.download.VideoDownloader
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.dsl.module

/** A client for YouTube's media servers, which refuse or slow down requests that look foreign. */
internal fun OkHttpClient.forYouTubeStreams(): OkHttpClient =
    newBuilder().addNetworkInterceptor(YouTubeStreamingInterceptor()).build()

@OptIn(UnstableApi::class)
val playerModule =
    module {
        single { PlayerConnection(androidContext()) }
        single { SpeedBoost() }
        single<Cache> { createMediaCache(androidContext()) }
        single<DownloadScheduler> { DownloadWorkScheduler(WorkManager.getInstance(androidContext())) }
        single {
            val settings = get<SettingsRepository>()
            VideoDownloader(
                youtube = get(),
                repository = get(),
                client = get<OkHttpClient>().forYouTubeStreams(),
                settings = settings::current,
                ioDispatcher = Dispatchers.IO,
            )
        }
        workerOf(::DownloadWorker)
    }
