package com.tally.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tally.data.backup.AutoBackup
import com.tally.data.backup.AutoBackupStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import java.util.concurrent.TimeUnit

/** Makes the daily backup at night, also when the app is closed. Does nothing while the backup is off. */
@HiltWorker
class AutoBackupWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val autoBackup: AutoBackup,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            if (autoBackup.run()) return Result.success()
            if (runAttemptCount < RETRIES) return Result.retry()
            val status = autoBackup.status.first()
            if (status is AutoBackupStatus.On && status.late) BackupNotifier.showLate(applicationContext)
            // The next daily run still comes after a failure.
            return Result.failure()
        }

        companion object {
            private const val WORK_NAME = "spendwise-auto-backup"
            private const val HOUR = 3
            private const val RETRIES = 3

            /** Queues the daily run, after the recurring payments of the day are in. Keeps one that is queued. */
            fun schedule(
                context: Context,
                now: Instant,
            ) {
                val delay = nextReminderDelayMillis(now, TimeZone.currentSystemDefault(), HOUR, 0)
                val request =
                    PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
                        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build()
                WorkManager.getInstance(context)
                    .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }
    }
