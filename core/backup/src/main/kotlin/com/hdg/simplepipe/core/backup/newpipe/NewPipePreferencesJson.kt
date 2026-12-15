package com.hdg.simplepipe.core.backup.newpipe

import com.hdg.simplepipe.core.backup.NewPipeSettings
import com.hdg.simplepipe.core.backup.NewPipeSettings.LeaveAction
import com.hdg.simplepipe.core.backup.NewPipeSettings.Theme
import com.hdg.simplepipe.core.backup.NewPipeSettings.VideoHeightLimit
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Reads the `preferences.json` entry of a NewPipe backup: NewPipe's `SharedPreferences` as one
 * JSON object, key to value. Only the keys listed here are read, by NewPipe's key names
 * (`settings_keys.xml`); every other key is ignored. Settings are optional: a file SimplePipe
 * cannot read gives no settings rather than failing the import.
 */
internal object NewPipePreferencesJson {
    fun read(bytes: ByteArray): NewPipeSettings {
        val root =
            try {
                Json.parseToJsonElement(bytes.decodeToString()) as? JsonObject
            } catch (_: SerializationException) {
                null
            } ?: return NewPipeSettings()
        return NewPipeSettings(
            theme = root.string("theme")?.let(::theme),
            maxVideoHeight = root.string("default_resolution")?.let(::heightLimit),
            maxVideoHeightOnMobileData = root.string("limit_mobile_data_usage")?.let(::heightLimit),
            watchHistory = root.boolean("enable_watch_history"),
            searchHistory = root.boolean("enable_search_history"),
            resumePlayback = root.boolean("enable_playback_resume"),
            onLeavePlayer = root.string("minimize_on_exit_key")?.let(::leaveAction),
        )
    }

    private fun theme(value: String): Theme? =
        when (value) {
            "auto_device_theme" -> Theme.SYSTEM
            "light_theme" -> Theme.LIGHT
            "dark_theme", "black_theme" -> Theme.DARK
            else -> null
        }

    /** `best_resolution` and `limit_data_usage_none` mean no limit; `1080p60` means 1080. */
    private fun heightLimit(value: String): VideoHeightLimit? =
        when (value) {
            "best_resolution", "limit_data_usage_none" -> {
                VideoHeightLimit.None
            }

            else -> {
                RESOLUTION
                    .matchEntire(value)
                    ?.groupValues
                    ?.get(1)
                    ?.toIntOrNull()
                    ?.let(VideoHeightLimit::Max)
            }
        }

    private fun leaveAction(value: String): LeaveAction? =
        when (value) {
            "minimize_on_exit_none_key" -> LeaveAction.STOP
            "minimize_on_exit_background_key" -> LeaveAction.BACKGROUND
            "minimize_on_exit_popup_key" -> LeaveAction.PICTURE_IN_PICTURE
            else -> null
        }

    private fun JsonObject.string(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.boolean(key: String): Boolean? =
        (get(key) as? JsonPrimitive)
            ?.takeUnless {
                it.isString
            }?.booleanOrNull

    private val RESOLUTION = Regex("""(\d{3,4})p(?:\d{2})?""")
}
