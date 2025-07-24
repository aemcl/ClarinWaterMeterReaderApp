package com.example.watermeterreader.room

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.watermeterreader.repository.MeterReadingRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val meterReadingRepository: MeterReadingRepository
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_SUCCESSFUL_FIRESTORE_SYNCS = "KEY_SUCCESSFUL_FIRESTORE_SYNCS"
        const val KEY_FAILED_FIRESTORE_SYNCS = "KEY_FAILED_FIRESTORE_SYNCS"
        const val KEY_TOTAL_ATTEMPTED_FOR_FIRESTORE = "KEY_TOTAL_ATTEMPTED_FOR_FIRESTORE"
        const val KEY_ERROR_MESSAGE = "KEY_ERROR_MESSAGE"
    }

    override suspend fun doWork(): Result {
        Log.d("SyncWorker", "Starting sync work (ID: ${this.id})...")

        return try {
            val syncResult = meterReadingRepository.syncLocalReadings()

            syncResult.fold(
                onSuccess = { (successfulFirestoreSyncs, failedFirestoreSyncs) ->
                    val totalAttemptedForFirestore = successfulFirestoreSyncs + failedFirestoreSyncs

                    Log.i("SyncWorker", "Repository sync finished. Firestore Successful: $successfulFirestoreSyncs, Firestore Failed: $failedFirestoreSyncs, Total Attempted for Firestore: $totalAttemptedForFirestore")

                    val outputData = workDataOf(
                        KEY_SUCCESSFUL_FIRESTORE_SYNCS to successfulFirestoreSyncs,
                        KEY_FAILED_FIRESTORE_SYNCS to failedFirestoreSyncs,
                        KEY_TOTAL_ATTEMPTED_FOR_FIRESTORE to totalAttemptedForFirestore
                    )

                    if (failedFirestoreSyncs > 0 && totalAttemptedForFirestore > 0) {
                        Log.i("SyncWorker", "Returning Result.success() but with $failedFirestoreSyncs Firestore failures reported in outputData.")
                        Result.success(outputData)
                    } else if (successfulFirestoreSyncs > 0 && failedFirestoreSyncs == 0) {
                        Log.i("SyncWorker", "All $successfulFirestoreSyncs items synced successfully to Firestore. Returning Result.success().")
                        Result.success(outputData)
                    } else if (totalAttemptedForFirestore == 0) {
                        Log.i("SyncWorker", "No items found to sync to Firestore by the repository. Returning Result.success().")
                        Result.success(outputData)
                    } else {
                        Log.w("SyncWorker", "All $failedFirestoreSyncs attempted items failed to sync to Firestore (or unexpected counts). Returning Result.failure().")
                        Result.failure(outputData)
                    }
                },
                onFailure = { exception ->
                    Log.e("SyncWorker", "Repository syncLocalReadings() returned failure.", exception)
                    val outputData = workDataOf(KEY_ERROR_MESSAGE to (exception.message ?: "Repository sync failed"))
                    Result.failure(outputData) // Or Result.retry() if appropriate
                }
            )
        } catch (e: Exception) {
            Log.e("SyncWorker", "Critical exception in doWork()", e)
            val outputData = workDataOf(KEY_ERROR_MESSAGE to (e.message ?: "Critical worker error"))
            Result.failure(outputData)
        }
    }
}