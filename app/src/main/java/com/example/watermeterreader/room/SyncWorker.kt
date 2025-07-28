package com.example.watermeterreader.room

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.repository.UserRepository
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.NetworkUtils
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val meterReadingRepository: MeterReadingRepository,
    private val userRepository: UserRepository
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

        // Get user’s area office to scope sync
        val userEmail = userRepository.getCurrentUserEmail()
        val areaOffice = if (userEmail != null) {
            userRepository.fetchUserDataByEmail(userEmail)
                .getOrNull()?.areaOffice ?: "default_area_office"
        } else {
            "default_area_office"
        }

        while (retryCount < MAX_RETRIES) {
            try {
                if (!NetworkUtils.isNetworkAvailable(appContext)) {
                    Log.i("SyncWorker", "No network available, using local data for area: $areaOffice")
                    // Fetch from local database
                    val localReadings = withContext(Dispatchers.IO) {
                        meterReadingRepository.meterReadingDao.getUnsyncedReadingsList()
                            .map { it.toMeterReadingData() }
                    }
                    Log.d("SyncWorker", "Found ${localReadings.size} unsynced local readings")
                    return Result.success(workDataOf(KEY_ERROR_MESSAGE to "Offline, using local data"))
                }

                // Sync with Firestore
                val syncResult = meterReadingRepository.syncLocalReadings()
                return syncResult.fold(
                    onSuccess = { (successfulFirestoreSyncs, failedFirestoreSyncs) ->
                        val totalAttemptedForFirestore = successfulFirestoreSyncs + failedFirestoreSyncs
                        Log.i("SyncWorker", "Sync finished for area: $areaOffice. Firestore Successful: $successfulFirestoreSyncs, Firestore Failed: $failedFirestoreSyncs")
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
                        Log.e("SyncWorker", "Sync failed for area: $areaOffice on attempt ${retryCount + 1}", exception)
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