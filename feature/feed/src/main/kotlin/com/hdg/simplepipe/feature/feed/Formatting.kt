package com.hdg.simplepipe.feature.feed

import android.icu.text.CompactDecimalFormat
import android.text.format.DateUtils
import java.util.Locale

/** `m:ss` or `h:mm:ss`. */
internal fun formatDuration(seconds: Long): String {
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val rest = seconds % SECONDS_PER_MINUTE
    return if (hours > 0) {
        "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, rest)
    } else {
        "%d:%02d".format(Locale.ROOT, minutes, rest)
    }
}

/** Short count such as "1.2K" or "3,4 M", in the user's locale. */
internal fun formatCount(
    count: Long,
    locale: Locale = Locale.getDefault(),
): String = CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).format(count)

/** "3 hours ago", "2 days ago", in the user's language. */
internal fun formatRelativeDate(
    epochMillis: Long,
    now: Long = System.currentTimeMillis(),
): String =
    DateUtils
        .getRelativeTimeSpanString(epochMillis, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE)
        .toString()

private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
