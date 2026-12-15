package com.hdg.simplepipe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.settings.ThemeMode
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.ui.SimplePipeApp
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val settingsRepository: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            // Nothing is drawn until the settings are read (a few milliseconds), rather than a
            // first frame in the wrong theme.
            val settings: Settings? by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            settings?.let { current ->
                SimplePipeTheme(
                    darkTheme =
                        when (current.theme) {
                            ThemeMode.SYSTEM -> isSystemInDarkTheme()
                            ThemeMode.LIGHT -> false
                            ThemeMode.DARK -> true
                        },
                    dynamicColor = current.dynamicColor,
                ) {
                    SimplePipeApp()
                }
            }
        }
    }
}
