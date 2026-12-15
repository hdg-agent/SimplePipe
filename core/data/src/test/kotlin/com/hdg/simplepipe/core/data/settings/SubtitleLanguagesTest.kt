package com.hdg.simplepipe.core.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SubtitleLanguagesTest {
    @Test
    fun theDeviceLanguageComesFirstThenTheOthersByName() {
        val choices = subtitleLanguageChoices(deviceLocale = Locale.FRANCE, displayLocale = Locale.FRENCH)

        assertEquals(SubtitleLanguage("fr", "Français"), choices.first())
        assertEquals(1, choices.count { it.tag == "fr" })
        val others = choices.drop(1).map { it.label }
        assertEquals(others.sortedBy { it.lowercase(Locale.FRENCH) }, others)
        assertEquals(Settings.SUBTITLE_LANGUAGE_CHOICES.size, choices.size)
    }

    @Test
    fun anUnlistedDeviceLanguageIsAdded() {
        val choices =
            subtitleLanguageChoices(deviceLocale = Locale.forLanguageTag("ca-ES"), displayLocale = Locale.ENGLISH)

        assertEquals("ca", choices.first().tag)
        assertEquals(Settings.SUBTITLE_LANGUAGE_CHOICES.size + 1, choices.size)
    }

    @Test
    fun aLanguageMatchesItsRegionalVariants() {
        assertTrue(languageMatches("en-GB", "en"))
        assertTrue(languageMatches("pt_BR", "pt-BR"))
        assertTrue(languageMatches("FR", "fr"))
        assertFalse(languageMatches("en", "en-GB"))
        assertFalse(languageMatches("zh-Hant", "zh-Hans"))
        assertFalse(languageMatches("de", "fr"))
    }
}
