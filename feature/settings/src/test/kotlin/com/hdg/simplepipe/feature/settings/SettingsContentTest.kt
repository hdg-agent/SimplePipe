package com.hdg.simplepipe.feature.settings

import android.content.Context
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.data.model.AppVersion
import com.hdg.simplepipe.core.data.settings.Settings
import com.hdg.simplepipe.core.data.settings.ThemeMode
import com.hdg.simplepipe.core.data.settings.subtitleLanguageChoices
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The settings screen on Robolectric: rows, their accessibility roles, the drop-down lists and the dialogs. */
@RunWith(RobolectricTestRunner::class)
class SettingsContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun choosingAThemeInTheListReportsIt() {
        var chosen: ThemeMode? = null
        show(SettingsActions(onTheme = { chosen = it }))

        compose.onNode(hasText(string(R.string.settings_theme)) and isDropdownList()).performClick()
        compose.onNode(hasText(string(R.string.settings_theme_system)) and isRadioButton()).assertIsSelected()
        compose.onNode(hasText(string(R.string.settings_theme_dark)) and isRadioButton()).performClick()

        assertEquals(ThemeMode.DARK, chosen)
        compose.onNodeWithText(string(R.string.settings_theme_dark)).assertDoesNotExist()
    }

    @Test
    fun aLongListOpensOnTheSelectedValue() {
        var chosen: String? = "unset"
        val last = subtitleLanguageChoices().last()
        show(
            SettingsActions(onSubtitleLanguage = { chosen = it }),
            settings = Settings(subtitleLanguage = last.tag),
        )

        val row = hasText(string(R.string.settings_subtitle_language)) and isDropdownList()
        compose.onNode(hasScrollAction()).performScrollToNode(row)
        compose.onNode(row).performClick()
        compose
            .onNode(hasText(last.label) and isRadioButton())
            .assertIsSelected()
        // Robolectric does not keep the menu's window inside the screen as Android does, so where
        // the row is decides whether the value is on screen: check the position in the list.
        val scroll =
            compose
                .onNode(hasScrollAction() and hasAnyDescendant(isRadioButton()))
                .fetchSemanticsNode()
                .config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(scroll.maxValue() > 0f)
        assertEquals(scroll.maxValue(), scroll.value(), 0f)

        compose
            .onNode(hasText(string(R.string.settings_subtitle_language_none)) and isRadioButton())
            .performScrollTo()
            .performClick()
        assertNull(chosen)
    }

    @Test
    fun aSwitchRowTogglesAsOneSwitch() {
        var enabled: Boolean? = null
        show(
            SettingsActions(onBackgroundPlayback = { enabled = it }),
            settings = Settings(backgroundPlayback = false),
        )

        val row = hasText(string(R.string.settings_background_playback)) and isSwitch()
        compose.onNode(hasScrollAction()).performScrollToNode(row)
        compose.onNode(row).assertIsOff().performClick()

        assertEquals(true, enabled)
    }

    @Test
    fun clearingTheHistoryAsksFirst() {
        var cleared = 0
        show(SettingsActions(onClearWatchHistory = { cleared++ }))

        val clear = hasText(string(R.string.settings_clear_history))
        compose.onNode(hasScrollAction()).performScrollToNode(clear)
        compose.onNode(clear).performClick()
        assertEquals("Nothing is cleared before the confirmation", 0, cleared)

        compose.onNodeWithText(string(R.string.settings_clear)).performClick()
        assertEquals(1, cleared)
    }

    private fun show(
        actions: SettingsActions,
        settings: Settings = Settings(),
    ) {
        compose.setContent {
            SimplePipeTheme {
                SettingsContent(settings = settings, appVersion = AppVersion("1.0.0", 100001), actions = actions)
            }
        }
    }

    private fun string(id: Int) = context.getString(id)

    private fun isDropdownList() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)

    private fun isRadioButton() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    private fun isSwitch() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
}
