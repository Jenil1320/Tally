package com.tally.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tally.domain.fx.ConvertPendingPayments
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Converts foreign payments that were captured with no connection. Runs when the
 * phone is next online, and tries again later if the rate source has a fault.
 */
@HiltWorker
class ConversionWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val convertPendingPayments: ConvertPendingPayments,
        private val captureConfirmation: CaptureConfirmation,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val outcome = convertPendingPayments()
            outcome.convertedIds.forEach { captureConfirmation.post(it) }
            return if (outcome.tryAgain) Result.retry() else Result.success()
        }

        companion object {
            private const val WORK_NAME = "tally-convert-pending"

            /** Queues a run. A new run waits behind one in progress, so a payment added meanwhile is not missed. */
            fun schedule(context: Context) {
                val request =
                    OneTimeWorkRequestBuilder<ConversionWorker>()
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build()
                WorkManager.getInstance(context)
                    .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
            }
        }
    }
