package com.hdg.simplepipe.feature.subscriptions

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hdg.simplepipe.core.backup.NewPipeSettings
import com.hdg.simplepipe.core.backup.NewPipeSettings.LeaveAction
import com.hdg.simplepipe.core.backup.NewPipeSettings.Theme
import com.hdg.simplepipe.core.backup.NewPipeSettings.VideoHeightLimit
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.settings.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NewPipeSettingsImportTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val repository =
        SettingsRepository(
            PreferenceDataStoreFactory.create(
                scope = dataStoreScope,
            ) { folder.root.resolve("settings.preferences_pb") },
        )

    @After
    fun tearDown() {
        dataStoreScope.cancel()
    }

    @Test
    fun appliesEverySettingTheBackupHolds() =
        runTest {
            repository.apply(
                NewPipeSettings(
                    theme = Theme.DARK,
                    maxVideoHeight = VideoHeightLimit.None,
                    maxVideoHeightOnMobileData = VideoHeightLimit.Max(480),
                    watchHistory = false,
                    searchHistory = false,
                    resumePlayback = false,
                    onLeavePlayer = LeaveAction.STOP,
                ),
            )

            assertEquals(
                Settings(
                    theme = ThemeMode.DARK,
                    maxVideoHeightUnmetered = null,
                    maxVideoHeightMetered = 480,
                    recordWatchHistory = false,
                    rememberSearches = false,
                    resumePlayback = false,
                    backgroundPlayback = false,
                    autoPictureInPicture = false,
                ),
                repository.current(),
            )
        }

    @Test
    fun leavesOtherSettingsAlone() =
        runTest {
            repository.setTheme(ThemeMode.LIGHT)

            repository.apply(NewPipeSettings(onLeavePlayer = LeaveAction.PICTURE_IN_PICTURE))

            val settings = repository.current()
            assertEquals(ThemeMode.LIGHT, settings.theme)
            assertEquals(true, settings.backgroundPlayback)
            assertEquals(true, settings.autoPictureInPicture)
        }

    @Test
    fun aHeightSimplePipeDoesNotOfferRoundsDown() =
        runTest {
            repository.apply(NewPipeSettings(maxVideoHeight = VideoHeightLimit.Max(1000)))

            assertEquals(720, repository.current().maxVideoHeightUnmetered)
        }
}
