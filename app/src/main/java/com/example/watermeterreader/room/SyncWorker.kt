package com.example.watermeterreader.room

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.utils.NetworkUtils
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val meterReadingRepository: MeterReadingRepository
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_SUCCESSFUL_FIRESTORE_SYNCS = "KEY_SUCCESSFUL_FIRESTORE_SYNCS"
        const val KEY_FAILED_FIRESTORE_SYNCS = "KEY_FAILED_FIRESTORE_SYNCS"
        const val KEY_TOTAL_ATTEMPTED_FOR_FIRESTORE = "KEY_TOTAL_ATTEMPTED_FOR_FIRESTORE"
        const val KEY_ERROR_MESSAGE = "KEY_ERROR_MESSAGE"
        private const val MAX_RETRIES = 3
    }

    override suspend fun doWork(): Result {
        Log.d("SyncWorker", "Starting sync work (ID: ${this.id})...")
        var retryCount = 0

        while (retryCount < MAX_RETRIES) {
            try {
                if (!NetworkUtils.isNetworkAvailable(appContext)) {
                    Log.i("SyncWorker", "No network available, skipping sync")
                    return Result.success(workDataOf(KEY_ERROR_MESSAGE to "Offline, sync skipped"))
                }
                val syncResult = meterReadingRepository.syncLocalReadings()
                return syncResult.fold(
                    onSuccess = { (successfulFirestoreSyncs, failedFirestoreSyncs) ->
                        val totalAttemptedForFirestore = successfulFirestoreSyncs + failedFirestoreSyncs
                        Log.i("SyncWorker", "Sync finished. Firestore Successful: $successfulFirestoreSyncs, Firestore Failed: $failedFirestoreSyncs")
                        val outputData = workDataOf(
                            KEY_SUCCESSFUL_FIRESTORE_SYNCS to successfulFirestoreSyncs,
                            KEY_FAILED_FIRESTORE_SYNCS to failedFirestoreSyncs,
                            KEY_TOTAL_ATTEMPTED_FOR_FIRESTORE to totalAttemptedForFirestore
                        )
                        if (failedFirestoreSyncs > 0 && totalAttemptedForFirestore > 0) {
                            Result.retry()
                        } else {
                            Result.success(outputData)
                        }
                    },
                    onFailure = { exception ->
                        Log.e("SyncWorker", "Sync failed on attempt ${retryCount + 1}", exception)
                        if (retryCount + 1 < MAX_RETRIES) Result.retry() else Result.failure(
                            workDataOf(KEY_ERROR_MESSAGE to (exception.message ?: "Sync failed"))
                        )
                    }
                )
            } catch (e: Exception) {
                Log.e("SyncWorker", "Critical exception on attempt ${retryCount + 1}", e)
                if (retryCount + 1 < MAX_RETRIES) {
                    retryCount++
                    delay(2000L * (retryCount + 1)) // Exponential backoff
                    continue
                }
                return Result.failure(workDataOf(KEY_ERROR_MESSAGE to (e.message ?: "Critical worker error")))
            }
        }
        return Result.failure(workDataOf(KEY_ERROR_MESSAGE to "Max retries reached"))
    }
}