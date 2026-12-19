package com.hdg.simplepipe.core.data.work

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.hdg.simplepipe.core.data.settings.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

/** Schedules the periodic background refresh of the feed. */
class FeedRefreshScheduler(
    private val workManager: WorkManager,
) {
    /**
     * Refreshes every [interval] while a network is available and the battery is not low.
     * Calling it again with the same settings keeps the current schedule; other settings replace it.
     */
    fun schedule(
        interval: Duration = DEFAULT_INTERVAL,
        unmeteredOnly: Boolean = false,
    ) {
        val constraints =
            Constraints
                .Builder()
                .setRequiredNetworkType(if (unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
        val request =
            PeriodicWorkRequestBuilder<FeedRefreshWorker>(interval.toJavaDuration())
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RATE_LIMIT_BACKOFF.toJavaDuration())
                .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Refreshes once as soon as a network is available, unless such a refresh is already pending. */
    fun refreshNow() {
        val request =
            OneTimeWorkRequestBuilder<FeedRefreshWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RATE_LIMIT_BACKOFF.toJavaDuration())
                .build()
        workManager.enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    /**
     * Keeps the periodic refresh in line with [settings] until cancelled: scheduled with the
     * chosen interval and network, or cancelled when the user turned it off.
     */
    suspend fun follow(settings: Flow<Settings>) {
        settings
            .map { it.feedRefreshInterval.duration to it.feedRefreshUnmeteredOnly }
            .distinctUntilChanged()
            .collect { (interval, unmeteredOnly) ->
                if (interval == null) cancel() else schedule(interval, unmeteredOnly)
            }
    }

    fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    companion object {
        const val WORK_NAME = "feed-refresh"
        const val ONE_TIME_WORK_NAME = "feed-refresh-now"
        val DEFAULT_INTERVAL = 6.hours

        /** First wait after YouTube rate limited a refresh; it doubles on each new limit. */
        val RATE_LIMIT_BACKOFF = 30.minutes
    }
}
