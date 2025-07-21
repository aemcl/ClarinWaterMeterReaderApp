package com.example.watermeterreader.room

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.util.Date

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: MeterReadingDao,
    private val firestore: FirebaseFirestore
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!NetworkUtils.isNetworkAvailable(applicationContext)) {
            Log.d("SyncWorker", "No network available, retrying later.")
            return Result.retry()
        }

        val unsyncedReadings = dao.getUnsyncedReadings().first()
        if (unsyncedReadings.isEmpty()) {
            Log.d("SyncWorker", "No readings to sync.")
            return Result.success()
        }

        Log.d("SyncWorker", "Found ${unsyncedReadings.size} readings to sync.")
        var anyFailed = false
        unsyncedReadings.forEach { reading ->
            try {
                val firestoreId = firestore.runTransaction { transaction ->
                    val newReadingRef = firestore.collection("meterReadings").document()
                    val meterReadingData = reading.toMeterReadingData().copy(readingID = newReadingRef.id)
                    transaction.set(newReadingRef, meterReadingData)
                    transaction.update(
                        firestore.collection("consumers").document(reading.consumerAccountNumber),
                        mapOf(
                            "lastRecordedReading" to reading.presentReading.toInt(),
                            "lastReadingDate" to Timestamp(Date(reading.readingDate))
                        )
                    )
                    newReadingRef.id // Return the ID for use after transaction
                }.await()
                dao.markReadingAsSynced(reading.meterSerial, firestoreId)
                Log.d("SyncWorker", "Successfully synced reading: ${reading.meterSerial}")
            } catch (e: Exception) {
                Log.e("SyncWorker", "Error syncing reading: ${reading.meterSerial}", e)
                anyFailed = true
            }
        }
        return if (anyFailed) Result.retry() else Result.success()
    }
}