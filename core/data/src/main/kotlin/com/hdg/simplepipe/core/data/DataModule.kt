package com.hdg.simplepipe.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.work.WorkManager
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import com.hdg.simplepipe.core.data.work.FeedRefreshWorker
import com.hdg.simplepipe.core.extractor.network.YouTubeSession
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.dsl.module
import kotlin.time.Duration.Companion.days

val dataModule =
    module {
        // The cookies of a solved captcha outlive the process: YouTube keeps honouring them.
        single {
            val preferences = androidContext().getSharedPreferences(YOUTUBE_SESSION_FILE, Context.MODE_PRIVATE)
            YouTubeSession(
                initialCookies = preferences.getString(KEY_VERIFICATION_COOKIES, null),
                onCookiesChange = { cookies ->
                    preferences.edit().putString(KEY_VERIFICATION_COOKIES, cookies).apply()
                },
            )
        }
        single {
            SettingsRepository(
                PreferenceDataStoreFactory.create(
                    produceFile = { androidContext().preferencesDataStoreFile("settings") },
                ),
            )
        }
        single {
            val settings = get<SettingsRepository>()
            val session = get<YouTubeSession>()
            FeedRepository(
                database = get(),
                youtube = get(),
                policy = { FeedRefreshPolicy(horizon = settings.current().feedHorizonDays.days) },
                isRateLimited = session::isCoolingDown,
            )
        }
        single { SubscriptionRepository(database = get(), youtube = get()) }
        single { PlaylistRepository(database = get()) }
        single { HistoryRepository(database = get()) }
        single {
            DownloadRepository(
                database = get(),
                directory = androidContext().filesDir.resolve(DOWNLOADS_DIRECTORY),
                scheduler = get(),
            )
        }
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

/** In the app's private storage: removed with the app, invisible to others, never cleared by the system. */
private const val DOWNLOADS_DIRECTORY = "downloads"
private const val YOUTUBE_SESSION_FILE = "youtube_session"
private const val KEY_VERIFICATION_COOKIES = "verification_cookies"
