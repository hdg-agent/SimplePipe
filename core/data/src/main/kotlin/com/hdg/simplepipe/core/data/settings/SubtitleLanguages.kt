package com.hdg.simplepipe.core.data.settings

import java.util.Locale

/** A subtitle language that can be chosen, with its name in the display language. */
data class SubtitleLanguage(
    val tag: String,
    val label: String,
)

/**
 * The subtitle languages to offer: the device's language first, then [Settings.SUBTITLE_LANGUAGE_CHOICES]
 * in alphabetical order of their names in [displayLocale].
 */
fun subtitleLanguageChoices(
    deviceLocale: Locale = Locale.getDefault(),
    displayLocale: Locale = Locale.getDefault(),
): List<SubtitleLanguage> {
    val device = deviceLocale.language.takeIf(String::isNotBlank)
    val others =
        Settings.SUBTITLE_LANGUAGE_CHOICES
            .filterNot { device != null && languageMatches(it, device) }
            .map { SubtitleLanguage(it, subtitleLanguageLabel(it, displayLocale)) }
            .sortedBy { it.label.lowercase(displayLocale) }
    return listOfNotNull(device?.let { SubtitleLanguage(it, subtitleLanguageLabel(it, displayLocale)) }) + others
}

/** The name of [tag] in [displayLocale], capitalized, or the tag itself when unknown. */
fun subtitleLanguageLabel(
    tag: String,
    displayLocale: Locale = Locale.getDefault(),
): String =
    Locale
        .forLanguageTag(tag)
        .getDisplayName(displayLocale)
        .ifBlank { tag }
        .replaceFirstChar { it.titlecase(displayLocale) }

/**
 * Whether a track in language [trackTag] matches the wanted language [wanted]: the same tag, or
 * the same language when [wanted] names no region or script (`en` matches `en-GB`).
 */
fun languageMatches(
    trackTag: String,
    wanted: String,
): Boolean {
    val track = trackTag.replace('_', '-').lowercase(Locale.ROOT)
    val target = wanted.replace('_', '-').lowercase(Locale.ROOT)
    return track == target || ('-' !in target && track.substringBefore('-') == target)
}
