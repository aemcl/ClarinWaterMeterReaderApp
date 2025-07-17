package com.example.watermeterreader.room

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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
        val unsyncedReadings = dao.getUnsyncedReadings().first()
        if (unsyncedReadings.isEmpty()) {
            Log.d("SyncWorker", "No readings to sync.")
            return Result.success()
        }

        Log.d("SyncWorker", "Found ${unsyncedReadings.size} readings to sync.")
        var anyFailed = false
        unsyncedReadings.forEach { reading ->
            try {
                firestore.runTransaction { transaction ->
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
                    newReadingRef.id
                }.await()
                dao.markReadingAsSynced(reading.meterSerial, reading.readingID)
                Log.d("SyncWorker", "Successfully synced reading: ${reading.meterSerial}")
            } catch (e: Exception) {
                Log.e("SyncWorker", "Error syncing reading: ${reading.meterSerial}", e)
                anyFailed = true
            }
        }
        return if (anyFailed) Result.retry() else Result.success()
    }
}