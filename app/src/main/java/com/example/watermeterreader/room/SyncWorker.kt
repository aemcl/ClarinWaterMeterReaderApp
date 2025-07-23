package com.example.watermeterreader.room

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Date

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val meterReadingRepository: MeterReadingRepository // Injected
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("SyncWorker", "Starting sync work...")
        return try {
            val syncResult = meterReadingRepository.syncLocalReadings()

            syncResult.fold(
                onSuccess = { (successfulSyncs, failedSyncs) ->
                    Log.d("SyncWorker", "Sync finished. Successful: $successfulSyncs, Failed: $failedSyncs")
                    if (failedSyncs > 0) {
                        Result.retry() // Or Result.failure() if you don't want WorkManager to retry
                    } else {
                        Result.success()
                    }
                },
                onFailure = {
                    Log.e("SyncWorker", "Sync failed with general error", it)
                    Result.retry() // Or Result.failure()
                }
            )
        } catch (e: Exception) {
            Log.e("SyncWorker", "Exception in doWork", e)
            Result.failure()
        }
    }
}