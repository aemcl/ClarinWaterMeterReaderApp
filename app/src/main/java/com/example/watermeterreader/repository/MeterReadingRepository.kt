//for connection to firebase and local database
package com.example.watermeterreader.repository

import android.util.Log
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.room.MeterReadingDAO
import com.example.watermeterreader.room.toLocalMeterReadingData
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeterReadingRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val localDao: MeterReadingDAO,
) {
    private val readingsCollection = firestore.collection("meterReadings")
    private val consumersCollection = firestore.collection("consumers")

    suspend fun saveReadingAndUpdateConsumer(
        meterReadingData: MeterReadingData,
        consumerDocumentId: String,
        newLastRecordedReadingForConsumer: Int
    ): Result<MeterReadingData> {
        val localReading = meterReadingData.toLocalMeterReadingData(isSynced = false)
        val localId = localDao.insertReading(localReading)

        try {
            val savedDataFromFirestore = firestore.runTransaction { transaction ->
                val newReadingRef = readingsCollection.document()
                val finalReadingDataWithFirestoreId = meterReadingData.copy(readingID = newReadingRef.id)
                transaction.set(newReadingRef, finalReadingDataWithFirestoreId)

                val consumerRef = consumersCollection.document(consumerDocumentId)
                transaction.update(
                    consumerRef,
                    mapOf(
                        "lastRecordedReading" to newLastRecordedReadingForConsumer,
                        "lastReadingDate" to finalReadingDataWithFirestoreId.readingDate // Use timestamp from synced data
                    )
                )
                finalReadingDataWithFirestoreId
            }.await()

            localDao.markReadingAsSynced(localId.toInt(), savedDataFromFirestore.readingID)
            Log.d("MeterReadingRepository", "Reading saved locally and synced to Firestore: ${savedDataFromFirestore.readingID}")
            return Result.success(savedDataFromFirestore)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Saved locally, but Firestore sync failed. Will sync later.", e)
            return Result.success(meterReadingData.copy(readingID = "")) // Indicate not fully synced yet
        }
    }

    suspend fun syncOfflineReadings(): Result<Unit> {
        // if (!isOnline()) return Result.failure(Exception("No internet connection"))

        val unsyncedReadings = localDao.getUnsyncedReadings()
        if (unsyncedReadings.isEmpty()) {
            Log.d("MeterReadingRepository", "No readings to sync.")
            return Result.success(Unit)
        }

        Log.d("MeterReadingRepository", "Attempting to sync ${unsyncedReadings.size} readings.")
        var allSuccessful = true
        for (localReading in unsyncedReadings) {
            try {
                val meterReadingForUpload = localReading.toMeterReadingData()

                val newReadingRef = readingsCollection.document() // Generate new ID for Firestore
                val finalReadingDataWithFirestoreId = meterReadingForUpload.copy(readingID = newReadingRef.id)

                firestore.runTransaction { transaction ->
                    transaction.set(newReadingRef, finalReadingDataWithFirestoreId)

                    val consumerRef = consumersCollection.document(meterReadingForUpload.consumerAccountNumber) // Assuming account number is doc ID
                    transaction.update(
                        consumerRef,
                        mapOf(
                            "lastRecordedReading" to meterReadingForUpload.presentReading,
                            "lastReadingDate" to meterReadingForUpload.readingDate
                        )
                    )
                }.await()


                localDao.markReadingAsSynced(localReading.id, newReadingRef.id)
                Log.d("MeterReadingRepository", "Successfully synced local reading ID ${localReading.id} to Firestore ID ${newReadingRef.id}")

            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error syncing local reading ID ${localReading.id}", e)
                allSuccessful = false
            }
        }
        return if (allSuccessful) Result.success(Unit) else Result.failure(Exception("Some readings failed to sync."))
    }

    suspend fun getReadingsForConsumer(consumerAccountNumber: String): Result<List<MeterReadingData>> {
        return try {
            val querySnapshot = readingsCollection
                .whereEqualTo("consumerAccountNumber", consumerAccountNumber)
                .orderBy("readingDate", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val readings = querySnapshot.toObjects(MeterReadingData::class.java)
            Result.success(readings)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAllReadings(): Result<List<MeterReadingData>> {
        return try {
            val localReadings = localDao.getAllLocalReadings().map { it.toMeterReadingData(it.readingID) }
            Log.d("MeterReadingRepository", "Fetched ${localReadings.size} readings from local DB")
            Result.success(localReadings)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching all readings from local DB", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAllReadings(): Result<Unit> {
        return try {
            val querySnapshot = readingsCollection.get().await()
            val batch = firestore.batch()
            querySnapshot.documents.forEach { document ->
                batch.delete(document.reference)
            }
            batch.commit().await()
            Log.d("MeterReadingRepository", "All readings deleted successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error deleting all readings", e)
            Result.failure(e)
        }
    }
}