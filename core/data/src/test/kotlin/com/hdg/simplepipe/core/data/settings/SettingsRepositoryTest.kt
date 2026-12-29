package com.hdg.simplepipe.core.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    // DataStore runs its file I/O on its own scope, as in the app.
    private val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val dataStore =
        PreferenceDataStoreFactory.create(scope = dataStoreScope) { folder.root.resolve("settings.preferences_pb") }
    private val repository = SettingsRepository(dataStore)

    @After
    fun tearDown() {
        dataStoreScope.cancel()
    }

    @Test
    fun anEmptyStoreGivesTheDefaults() =
        runTest {
            assertEquals(Settings(), repository.current())
        }

    @Test
    fun changesAreStoredAndRead() =
        runTest {
            repository.setTheme(ThemeMode.DARK)
            repository.setFeedHorizonDays(365)
            repository.setFeedRefreshInterval(RefreshInterval.OFF)
            repository.setRecordWatchHistory(false)
            repository.setAutoplayNext(false)

            val settings = repository.current()
            assertEquals(ThemeMode.DARK, settings.theme)
            assertEquals(365, settings.feedHorizonDays)
            assertEquals(RefreshInterval.OFF, settings.feedRefreshInterval)
            assertEquals(false, settings.recordWatchHistory)
            assertEquals(false, settings.autoplayNext)
        }

    @Test
    fun noLimitIsDistinctFromTheDefaultHeight() =
        runTest {
            assertEquals(720, repository.current().maxVideoHeightMetered)

            repository.setMaxVideoHeight(metered = true, height = null)
            assertNull(repository.current().maxVideoHeightMetered)

            repository.setMaxVideoHeight(metered = false, height = 1080)
            assertEquals(1080, repository.current().maxVideoHeightUnmetered)
        }

    @Test
    fun theDownloadQualityIsKept() =
        runTest {
            assertEquals(720, repository.current().downloadHeight)

            repository.setDownloadHeight(1080)
            assertEquals(1080, repository.current().downloadHeight)

            repository.setDownloadHeight(null)
            assertNull(repository.current().downloadHeight)
        }

    @Test
    fun theSpeedAndAFixedQualityAreKept() =
        runTest {
            repository.setPlaybackSpeed(1.5f)
            repository.setVideoHeight(1080)
            assertEquals(1.5f, repository.current().playbackSpeed, 0f)
            assertEquals(1080, repository.current().videoHeight)

            repository.setVideoHeight(null)
            assertNull(repository.current().videoHeight)
        }

    @Test
    fun theSubtitleLanguageCanBeSetAndCleared() =
        runTest {
            assertNull(repository.current().subtitleLanguage)

            repository.setSubtitleLanguage("pt-BR")
            assertEquals("pt-BR", repository.current().subtitleLanguage)

            repository.setSubtitleLanguage(null)
            assertNull(repository.current().subtitleLanguage)
        }

    @Test
    fun invalidStoredValuesFallBackToTheDefaults() =
        runTest {
            dataStore.edit {
                it[stringPreferencesKey("theme")] = "SEPIA"
                it[intPreferencesKey("feed_horizon_days")] = -3
                it[intPreferencesKey("max_video_height_metered")] = -1
                it[stringPreferencesKey("subtitle_language")] = " "
            }

            assertEquals(Settings(), repository.current())
        }
}
