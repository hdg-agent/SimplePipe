package com.hdg.simplepipe

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.hdg.simplepipe.core.backup.backupModule
import com.hdg.simplepipe.core.data.DownloadRepository
import com.hdg.simplepipe.core.data.dataModule
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import com.hdg.simplepipe.core.database.databaseModule
import com.hdg.simplepipe.core.extractor.extractorModule
import com.hdg.simplepipe.core.player.playerModule
import com.hdg.simplepipe.core.ui.uiModule
import com.hdg.simplepipe.crash.CrashReporter
import com.hdg.simplepipe.di.appModule
import com.hdg.simplepipe.feature.channel.channelModule
import com.hdg.simplepipe.feature.feed.feedModule
import com.hdg.simplepipe.feature.library.libraryModule
import com.hdg.simplepipe.feature.player.playerFeatureModule
import com.hdg.simplepipe.feature.playlist.playlistModule
import com.hdg.simplepipe.feature.search.searchModule
import com.hdg.simplepipe.feature.settings.settingsModule
import com.hdg.simplepipe.feature.subscriptions.subscriptionsModule
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import org.koin.dsl.module

class SimplePipeApplication :
    Application(),
    SingletonImageLoader.Factory {
    /** Lives as long as the process: the application is never destroyed before it. */
    private val applicationScope = MainScope()

    override fun onCreate() {
        super.onCreate()
        // First, so that a crash while starting is reported too.
        val crashReporter =
            CrashReporter(
                directory = filesDir.resolve(CRASH_DIRECTORY),
                environment =
                    "SimplePipe ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), " +
                        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), " +
                        "${Build.MANUFACTURER} ${Build.MODEL}",
            ).apply { install() }
        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.ERROR)
            androidContext(this@SimplePipeApplication)
            workManagerFactory()
            modules(
                module { single { crashReporter } },
                appModule,
                databaseModule,
                backupModule,
                extractorModule,
                dataModule,
                playerModule,
                uiModule,
                feedModule,
                subscriptionsModule,
                searchModule,
                channelModule,
                playlistModule,
                libraryModule,
                playerFeatureModule,
                settingsModule,
            )
        }
        // Schedules the feed refresh as the settings say, and follows their changes. An unchanged
        // schedule is kept as is.
        applicationScope.launch { get<FeedRefreshScheduler>().follow(get<SettingsRepository>().settings) }
        applicationScope.launch { get<DownloadRepository>().deleteOrphanFiles() }
    }

    /**
     * Thumbnails and avatars share the extractor's OkHttp client: one connection pool. Their
     * caches have explicit bounds: a quarter of the app's memory, and a disk cache that the
     * system may clear when storage runs low.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { get<OkHttpClient>() })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, IMAGE_MEMORY_CACHE_PERCENT).build() }
            .diskCache {
                DiskCache
                    .Builder()
                    .directory(cacheDir.resolve(IMAGE_DISK_CACHE_DIRECTORY).toOkioPath())
                    .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                    .build()
            }.build()

    private companion object {
        const val CRASH_DIRECTORY = "crash"
        const val IMAGE_MEMORY_CACHE_PERCENT = 0.25
        const val IMAGE_DISK_CACHE_DIRECTORY = "images"
        const val IMAGE_DISK_CACHE_BYTES = 256L * 1024 * 1024
    }
}
