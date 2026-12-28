package com.hdg.simplepipe.core.player.download

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.text.format.Formatter
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hdg.simplepipe.core.data.DownloadRepository
import com.hdg.simplepipe.core.data.DownloadScheduler
import com.hdg.simplepipe.core.player.R
import kotlinx.coroutines.CancellationException

/**
 * Downloads the queued videos one after the other, until none is left. It runs as a foreground
 * service with a progress notification: a video takes longer than the ten minutes WorkManager
 * gives to background work. Interrupted (no network, reboot), it starts again by itself and
 * finds the interrupted video first in the queue.
 */
internal class DownloadWorker(
    context: Context,
    parameters: WorkerParameters,
    private val repository: DownloadRepository,
    private val downloader: VideoDownloader,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        while (true) {
            val pending = repository.next() ?: return Result.success()
            showProgress(pending.title, bytes = 0, total = null)
            downloader.download(pending) { bytes, total -> showProgress(pending.title, bytes, total) }
        }
    }

    private suspend fun showProgress(
        title: String,
        bytes: Long,
        total: Long?,
    ) {
        val notification = notification(title, bytes, total)
        try {
            setForeground(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                } else {
                    ForegroundInfo(NOTIFICATION_ID, notification)
                },
            )
        } catch (cancelled: CancellationException) {
            // An IllegalStateException too, on the JVM.
            throw cancelled
        } catch (exception: IllegalStateException) {
            // Android 12+ refuses it to work restarted while the app is in the background: go on
            // without, for as long as the system allows.
            Log.w(LOG_TAG, "Downloading without a foreground service", exception)
        }
    }

    private fun notification(
        title: String,
        bytes: Long,
        total: Long?,
    ): Notification {
        val context = applicationContext
        NotificationManagerCompat.from(context).createNotificationChannel(
            NotificationChannelCompat
                .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(context.getString(R.string.player_downloads_channel))
                .build(),
        )
        val percent = if (total != null && total > 0) (bytes * PERCENT / total).toInt() else 0
        return NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(
                total?.let {
                    context.getString(
                        R.string.player_downloads_progress,
                        Formatter.formatShortFileSize(context, bytes),
                        Formatter.formatShortFileSize(context, it),
                    )
                },
            ).setProgress(PERCENT, percent, total == null)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(launchIntent(context))
            .build()
    }

    private fun launchIntent(context: Context): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { intent ->
            PendingIntent.getActivity(
                context,
                0,
                intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

    private companion object {
        const val LOG_TAG = "SimplePipe"
        const val CHANNEL_ID = "downloads"
        const val NOTIFICATION_ID = 2_001
        const val PERCENT = 100
    }
}

/** Runs [DownloadWorker] as soon as a network is available. */
internal class DownloadWorkScheduler(
    private val workManager: WorkManager,
) : DownloadScheduler {
    /**
     * Appended to a run in progress rather than dropped: that run may already have found the
     * queue empty. A run with nothing left to do ends at once.
     */
    override fun schedule() {
        val request =
            OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    private companion object {
        const val WORK_NAME = "downloads"
    }
}
