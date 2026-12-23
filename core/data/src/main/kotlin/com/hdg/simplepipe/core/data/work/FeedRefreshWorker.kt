package com.hdg.simplepipe.core.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.hdg.simplepipe.core.data.FeedRepository

/**
 * Refreshes the whole feed in the background.
 *
 * WorkManager stops a worker after about ten minutes. Each subscription's refresh is saved as
 * soon as it ends and the least recently refreshed subscriptions go first, so an interrupted
 * run is continued by the next one instead of starting over.
 *
 * When YouTube rate limits the refresh, or the connection is lost, the worker asks to be retried
 * later, with the backoff set by [FeedRefreshScheduler], rather than waiting for the next period.
 */
class FeedRefreshWorker(
    context: Context,
    parameters: WorkerParameters,
    private val feedRepository: FeedRepository,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val report = feedRepository.refresh()
        if (report.rateLimited || report.offline) return Result.retry()
        return Result.success(
            workDataOf(
                KEY_REFRESHED to report.refreshed,
                KEY_FAILED to report.failures.size,
                KEY_NEW_VIDEOS to report.newVideos,
            ),
        )
    }

    companion object {
        const val KEY_REFRESHED = "refreshed"
        const val KEY_FAILED = "failed"
        const val KEY_NEW_VIDEOS = "new_videos"
    }
}
