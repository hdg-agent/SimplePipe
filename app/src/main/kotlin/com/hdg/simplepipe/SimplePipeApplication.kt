package com.hdg.simplepipe

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.hdg.simplepipe.core.backup.backupModule
import com.hdg.simplepipe.core.data.dataModule
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import com.hdg.simplepipe.core.database.databaseModule
import com.hdg.simplepipe.core.extractor.extractorModule
import com.hdg.simplepipe.core.player.playerModule
import com.hdg.simplepipe.core.ui.uiModule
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
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class SimplePipeApplication :
    Application(),
    SingletonImageLoader.Factory {
    /** Lives as long as the process: the application is never destroyed before it. */
    private val applicationScope = MainScope()

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.ERROR)
            androidContext(this@SimplePipeApplication)
            workManagerFactory()
            modules(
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
    }

    /** Thumbnails and avatars share the extractor's OkHttp client: one connection pool, one cache policy. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { get<OkHttpClient>() })) }
            .build()
}
