package com.hdg.simplepipe.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.work.WorkManager
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import com.hdg.simplepipe.core.data.work.FeedRefreshWorker
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.dsl.module
import kotlin.time.Duration.Companion.days

val dataModule =
    module {
        single {
            SettingsRepository(
                PreferenceDataStoreFactory.create(
                    produceFile = { androidContext().preferencesDataStoreFile("settings") },
                ),
            )
        }
        single {
            val settings = get<SettingsRepository>()
            FeedRepository(
                database = get(),
                youtube = get(),
                policy = { FeedRefreshPolicy(horizon = settings.current().feedHorizonDays.days) },
            )
        }
        single { SubscriptionRepository(database = get(), youtube = get()) }
        single { PlaylistRepository(database = get()) }
        single { HistoryRepository(database = get()) }
        single {
            val settings = get<SettingsRepository>()
            PlaybackRepository(
                database = get(),
                history = get(),
                recordHistory = { settings.current().recordWatchHistory },
                resumePlayback = { settings.current().resumePlayback },
            )
        }
        single {
            val settings = get<SettingsRepository>()
            SearchRepository(
                database = get(),
                youtube = get(),
                rememberQueries = { settings.current().rememberSearches },
            )
        }
        single { FeedRefreshScheduler(WorkManager.getInstance(androidContext())) }
        workerOf(::FeedRefreshWorker)
    }
