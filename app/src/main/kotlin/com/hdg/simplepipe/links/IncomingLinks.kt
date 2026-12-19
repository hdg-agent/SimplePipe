package com.hdg.simplepipe.links

import android.content.Intent

/**
 * The link that [this] intent brings: a YouTube URL opened with SimplePipe, or the text shared
 * to it ("Share > SimplePipe"). Null for any other intent, and for an intent that Android
 * delivers again because the user reopened SimplePipe from the recent apps: its link was
 * already opened.
 */
internal fun Intent.incomingLink(): String? {
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    val text =
        when (action) {
            Intent.ACTION_VIEW -> dataString
            Intent.ACTION_SEND -> getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            else -> null
        }
    return text?.takeIf(String::isNotBlank)
}
