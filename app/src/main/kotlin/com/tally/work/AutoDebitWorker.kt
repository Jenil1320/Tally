package com.tally.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tally.domain.autodebit.RecordAutoDebits
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import java.util.concurrent.TimeUnit

/** Records the day's auto debits early in the morning, also when the app is closed. */
@HiltWorker
class AutoDebitWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val recordAutoDebits: RecordAutoDebits,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            recordAutoDebits()
            return Result.success()
        }

        companion object {
            private const val WORK_NAME = "tally-auto-debits"
            private const val HOUR = 1

            /** Queues the daily run. A second call only moves it to the next [HOUR] o'clock. */
            fun schedule(
                context: Context,
                now: Instant,
            ) {
                val delay = nextReminderDelayMillis(now, TimeZone.currentSystemDefault(), HOUR, 0)
                val request =
                    PeriodicWorkRequestBuilder<AutoDebitWorker>(24, TimeUnit.HOURS)
                        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                        .build()
                WorkManager.getInstance(context)
                    .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
            }
        }
    }
