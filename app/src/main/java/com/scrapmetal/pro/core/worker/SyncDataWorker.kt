package com.scrapmetal.pro.core.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.utils.AppConstants
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * WorkManager Worker untuk sinkronisasi data offline ke Firestore
 * Dijalankan secara periodik setiap 15 menit (minimum WorkManager interval)
 */
@HiltWorker
class SyncDataWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val scrapItemRepository: ScrapItemRepository
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val warehouseId = inputData.getString(KEY_WAREHOUSE_ID)
                ?: return Result.failure()

            scrapItemRepository.syncFromRemote(warehouseId)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry()
            else Result.failure()
        }
    }

    companion object {
        const val KEY_WAREHOUSE_ID = "warehouse_id"

        /**
         * Jadwalkan sync periodik
         */
        fun schedule(context: Context, warehouseId: String) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val inputData = Data.Builder()
                .putString(KEY_WAREHOUSE_ID, warehouseId)
                .build()

            val request = PeriodicWorkRequestBuilder<SyncDataWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setInputData(inputData)
                .addTag(AppConstants.WORK_SYNC_DATA)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                AppConstants.WORK_SYNC_DATA,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(AppConstants.WORK_SYNC_DATA)
        }
    }
}
