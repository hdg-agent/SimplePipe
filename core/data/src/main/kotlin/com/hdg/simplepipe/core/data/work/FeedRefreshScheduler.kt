package com.hdg.simplepipe.core.data.work

import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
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
                .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Refreshes once as soon as a network is available, unless such a refresh is already pending. */
    fun refreshNow() {
        val request =
            OneTimeWorkRequestBuilder<FeedRefreshWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        workManager.enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    companion object {
        const val WORK_NAME = "feed-refresh"
        const val ONE_TIME_WORK_NAME = "feed-refresh-now"
        val DEFAULT_INTERVAL = 6.hours
    }
}
