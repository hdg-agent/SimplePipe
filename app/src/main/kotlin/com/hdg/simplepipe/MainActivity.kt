package com.hdg.simplepipe

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.settings.ThemeMode
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.links.incomingLink
import com.hdg.simplepipe.ui.SimplePipeApp
import org.koin.android.ext.android.inject

/**
 * The only activity. It is `singleTask`: a link opened from another app comes to the running
 * SimplePipe ([onNewIntent]) instead of starting a second one, with a second player screen.
 */
class MainActivity : ComponentActivity() {
    private val settingsRepository: SettingsRepository by inject()

    /** A link from another app, until the app shell opens it. */
    private var incomingLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // After a configuration change or a process death, the link was already opened.
        if (savedInstanceState == null) incomingLink = intent.incomingLink()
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
                    SimplePipeApp(incomingLink = incomingLink, onIncomingLinkConsume = { incomingLink = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.incomingLink()?.let { incomingLink = it }
    }
}
