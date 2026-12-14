package com.hdg.simplepipe

import android.app.Application
import com.hdg.simplepipe.core.backup.backupModule
import com.hdg.simplepipe.core.data.dataModule
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import com.hdg.simplepipe.core.database.databaseModule
import com.hdg.simplepipe.core.extractor.extractorModule
import com.hdg.simplepipe.di.appModule
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class SimplePipeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.ERROR)
            androidContext(this@SimplePipeApplication)
            workManagerFactory()
            modules(appModule, databaseModule, backupModule, extractorModule, dataModule)
        }
        // Keeps the existing schedule when nothing changed.
        get<FeedRefreshScheduler>().schedule()
    }
}
