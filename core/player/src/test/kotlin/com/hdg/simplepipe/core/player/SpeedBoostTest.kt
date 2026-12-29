package com.hdg.simplepipe.core.player

import android.os.Looper
import androidx.annotation.OptIn
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SpeedBoostTest {
    private val player = FakePlayer()
    private val boost = SpeedBoost()

    @Test
    fun theSpeedFromBeforeComesBack() {
        player.setPlaybackSpeed(1.25f)

        assertTrue(boost.start(player))
        assertEquals(2f, player.playbackParameters.speed)

        boost.stop()
        assertEquals(1.25f, player.playbackParameters.speed)
        assertFalse(boost.isActive)
    }

    @Test
    fun aPausedVideoIsNotSpedUp() {
        player.playing = false

        assertFalse(boost.start(player))
        boost.stop()

        assertEquals(1f, player.playbackParameters.speed)
    }

    @Test
    fun aVideoAlreadyAsFastIsLeftAlone() {
        player.setPlaybackSpeed(2f)

        assertFalse(boost.start(player))
        assertFalse(boost.isActive)
    }

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun theBoostedSpeedIsNotRemembered() =
        runTest {
            val settings = SettingsRepository(MemoryDataStore())
            val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
            val defaults = PlaybackDefaults(player, settings, scope, boost)
            player.addListener(defaults)
            defaults.restore()
            player.setPlaybackSpeed(1.5f)
            assertEquals(1.5f, settings.current().playbackSpeed)

            boost.start(player)
            assertEquals(2f, player.playbackParameters.speed)
            assertEquals(1.5f, settings.current().playbackSpeed)

            boost.stop()
            assertEquals(1.5f, settings.current().playbackSpeed)

            // A speed chosen afterwards is remembered again.
            player.setPlaybackSpeed(2f)
            assertEquals(2f, settings.current().playbackSpeed)
        }

    private class MemoryDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    @OptIn(UnstableApi::class)
    private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private var parameters = PlaybackParameters.DEFAULT
        var playing = true
            set(value) {
                field = value
                invalidateState()
            }

        override fun getState(): State =
            State
                .Builder()
                .setAvailableCommands(
                    Player.Commands
                        .Builder()
                        .addAllCommands()
                        .build(),
                ).setPlaylist(listOf(MediaItemData.Builder("video").build()))
                .setPlaybackState(STATE_READY)
                .setPlayWhenReady(playing, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackParameters(parameters)
                .build()

        override fun handleSetPlaybackParameters(playbackParameters: PlaybackParameters): ListenableFuture<*> {
            parameters = playbackParameters
            return Futures.immediateVoidFuture()
        }
    }
}
