package com.example.watermeterreader.repository

import android.util.Log
import com.example.watermeterreader.model.MeterReadingData
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.Result

@Singleton
class MeterReadingRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val readingsCollection = firestore.collection("meterReadings")
    private val consumersCollection = firestore.collection("consumers")

    suspend fun saveReadingAndUpdateConsumer(
        meterReadingData: MeterReadingData,
        consumerDocumentId: String,
        newLastRecordedReadingForConsumer: Int
    ): Result<MeterReadingData> {
        return try {
            val savedData = firestore.runTransaction { transaction ->
                val newReadingRef = readingsCollection.document()
                val finalReadingDataWithId = meterReadingData.copy(readingID = newReadingRef.id)
                transaction.set(newReadingRef, finalReadingDataWithId)

                val consumerRef = consumersCollection.document(consumerDocumentId)
                transaction.update(
                    consumerRef,
                    mapOf(
                        "lastRecordedReading" to newLastRecordedReadingForConsumer,
                        "lastReadingDate" to Timestamp.now()
                    )
                )
                finalReadingDataWithId
            }.await()

            Log.d("MeterReadingRepository", "Transaction successful for reading: ${savedData.readingID}")
            Result.success(savedData)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Transaction failed", e)
            Result.failure(e)
        }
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

    // Fetch all meter readings
    suspend fun getAllReadings(): Result<List<MeterReadingData>> {
        return try {
            val querySnapshot = readingsCollection
                .orderBy("readingDate", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val readings = querySnapshot.toObjects(MeterReadingData::class.java)
            Log.d("MeterReadingRepository", "Fetched ${readings.size} readings")
            Result.success(readings)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching all readings", e)
            Result.failure(e)
        }
    }

    // Delete all meter readings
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