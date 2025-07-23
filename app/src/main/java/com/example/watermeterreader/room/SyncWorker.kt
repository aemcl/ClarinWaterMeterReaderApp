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
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: MeterReadingDao,
    private val firestore: FirebaseFirestore,
    private val meterReadingRepository: MeterReadingRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            Log.d("SyncWorker", "Starting sync of local readings")
            meterReadingRepository.syncLocalReadings()
            Log.d("SyncWorker", "Sync completed successfully")
            return Result.success()
        } catch (e: Exception) {
            Log.e("SyncWorker", "Error syncing readings", e)
            return Result.retry()
        }
    }
}