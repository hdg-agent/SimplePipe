package com.hdg.simplepipe.core.data

import androidx.work.WorkManager
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import com.hdg.simplepipe.core.data.work.FeedRefreshWorker
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.dsl.module

val dataModule =
    module {
        single { FeedRepository(database = get(), youtube = get()) }
        single { SubscriptionRepository(database = get(), youtube = get()) }
        single { PlaylistRepository(database = get()) }
        single { HistoryRepository(database = get()) }
        single { PlaybackRepository(database = get(), history = get()) }
        single { SearchRepository(database = get(), youtube = get()) }
        single { FeedRefreshScheduler(WorkManager.getInstance(androidContext())) }
        workerOf(::FeedRefreshWorker)
    }
