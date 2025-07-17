package com.example.watermeterreader.repository

import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.room.MeterReadingDao
import com.example.watermeterreader.room.MeterReadingEntity
import com.example.watermeterreader.room.toEntity
import com.example.watermeterreader.room.toMeterReadingData
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch

@Singleton
class MeterReadingRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val localDao: MeterReadingDao,
) {
    private val readingsCollection = firestore.collection("meterReadings")
    private val consumersCollection = firestore.collection("consumers")

    suspend fun saveReadingAndUpdateConsumer(
        meterReadingData: MeterReadingData,
        consumerDocumentId: String,
        newLastRecordedReadingForConsumer: Int
    ): Result<MeterReadingData> {
        val consumer = consumersCollection.document(consumerDocumentId).get().await()
            .toObject(Consumer::class.java) ?: return Result.failure(Exception("Consumer not found"))
        // Ensure the meterReadingData instance has the serviceAddress before saving
        // If meterReadingData passed in doesn't have it, copy it here:
        val readingDataWithAddress = meterReadingData.copy(
            serviceAddress = consumer.serviceAddress // Ensure consumer model has serviceAddress
        )
        //Save Locally
        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            .format(meterReadingData.readingDate.toDate())
       val localReading = meterReadingData.toEntity(consumer, billingPeriod)
        localDao.insert(localReading)

        try {
            val savedDataFromFirestore = firestore.runTransaction { transaction ->
                val newReadingRef = readingsCollection.document()
                val finalReadingDataWithFirestoreId = readingDataWithAddress.copy(readingID = newReadingRef.id)
                transaction.set(newReadingRef, finalReadingDataWithFirestoreId)

                transaction.update(
                    consumersCollection.document(consumerDocumentId),
                    mapOf(
                        "lastRecordedReading" to newLastRecordedReadingForConsumer,
                        "lastReadingDate" to readingDataWithAddress.readingDate
                    )
                )
                finalReadingDataWithFirestoreId
            }.await()

            localDao.markReadingAsSynced(localReading.meterSerial, savedDataFromFirestore.readingID)
            Log.d("MeterReadingRepository", "Reading saved locally and synced to Firestore: ${savedDataFromFirestore.readingID}")
            return Result.success(savedDataFromFirestore)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Saved locally, but Firestore sync failed. Will sync later.", e)
            return Result.success(readingDataWithAddress.copy(readingID = "")) // Indicate not fully synced yet
        }
    }

    suspend fun getReadingsForConsumer(consumerAccountNumber: String): Result<List<MeterReadingData>> {
        return try {
            // Try local database first using the new DAO method
            val localConsumerReadings = localDao.getReadingsForConsumerAccount(consumerAccountNumber)
                .first() // This gives List<MeterReadingEntity>
                .map { it.toMeterReadingData() } // Map each entity in the list

            if (localConsumerReadings.isNotEmpty()) {
                Log.d("MeterReadingRepository", "Fetched ${localConsumerReadings.size} readings for $consumerAccountNumber from local DB")
                return Result.success(localConsumerReadings)
            }

            // Fetch from Firestore if not found locally or if local list is empty
            Log.d("MeterReadingRepository", "No local readings for $consumerAccountNumber, fetching from Firestore")
            val querySnapshot = readingsCollection
                .whereEqualTo("consumerAccountNumber", consumerAccountNumber)
                .orderBy("readingDate", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()
            val firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)
            Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} readings for $consumerAccountNumber from Firestore")
            Result.success(firestoreReadings)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching readings for $consumerAccountNumber", e)
            Result.failure(e)
        }
    }

    suspend fun getAllReadings(userAreaOffice: String? = null): Result<List<MeterReadingData>> {
        var localReadings: List<MeterReadingData> = emptyList()
        var firestoreReadings: List<MeterReadingData> = emptyList()
        var localError: Exception? = null
        var firestoreError: Exception? = null

        val isAreaSpecific = !userAreaOffice.isNullOrBlank()

        // 1. Fetch from Local Database
        try {
            val readingsFlow = if (isAreaSpecific) {
                Log.d("MeterReadingRepository", "Fetching local readings for area: $userAreaOffice")
                // You'll need a new DAO method for this: e.g., getAllReadingsByArea(area: String)
                // For now, let's assume you'll add it. If not, local will fetch all and filter later.
                // localDao.getAllReadingsByArea(userAreaOffice!!)
                // Fallback: fetch all and filter client-side (less ideal for large local DB)
                localDao.getAllReadings().first().filter { it.serviceAddress == userAreaOffice }
            } else {
                Log.d("MeterReadingRepository", "Fetching all local readings.")
                localDao.getAllReadings().first()
            }
            localReadings = readingsFlow.map { it.toMeterReadingData() }
            Log.d("MeterReadingRepository", "Fetched ${localReadings.size} total readings from local DB for history (Area: ${userAreaOffice ?: "All"})")
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching readings from local DB (Area: ${userAreaOffice ?: "All"})", e)
            localError = e
        }


        // 2. Fetch from Firestore Database
        try {
            val query = if (isAreaSpecific) {
                Log.d("MeterReadingRepository", "Fetching Firestore readings for area: $userAreaOffice")
                readingsCollection
                    .whereEqualTo("serviceAddress", userAreaOffice) // Filter by serviceAddress
                    .orderBy("readingDate", Query.Direction.DESCENDING)
            } else {
                Log.d("MeterReadingRepository", "Fetching all Firestore readings.")
                readingsCollection
                    .orderBy("readingDate", Query.Direction.DESCENDING)
            }
            val querySnapshot = query.get().await()
            firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)
            Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} total readings from Firestore for history (Area: ${userAreaOffice ?: "All"})")
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching readings from Firestore (Area: ${userAreaOffice ?: "All"})", e)
            firestoreError = e
        }

        // 3. Combine and Deduplicate Results
        val combinedReadings = (localReadings + firestoreReadings)
            .distinctBy {
                it.readingID.takeIf { id -> !id.isNullOrEmpty() }
                    ?: "${it.consumerAccountNumber}-${it.serviceAddress}-${it.readingDate.seconds}-${it.presentReading}" // Added serviceAddress to composite key
            }
            .sortedByDescending { it.readingDate }

        Log.d("MeterReadingRepository", "Combined total unique readings for history (Area: ${userAreaOffice ?: "All"}): ${combinedReadings.size}")

        // 4. Determine Success or Failure (same logic as before)
        return if (combinedReadings.isNotEmpty()) {
            Result.success(combinedReadings)
        } else {
            val errorToReport = firestoreError ?: localError
            if (errorToReport != null) {
                Log.e("MeterReadingRepository", "Both local and Firestore fetches failed or returned empty for area ${userAreaOffice ?: "All"}.", errorToReport)
                Result.failure(errorToReport)
            } else {
                Result.success(emptyList())
            }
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

    suspend fun deleteReadingsForUserInArea(userId: String, areaOffice: String): Result<Unit> {
        if (userId.isBlank() || areaOffice.isBlank()) {
            Log.w("MeterReadingRepo", "User ID or Area Office is blank. Cannot delete specific readings.")
            return Result.failure(IllegalArgumentException("User ID and Area Office must be provided."))
        }

        Log.d("MeterReadingRepo", "Attempting to delete readings for User ID: $userId in Area: $areaOffice")

        // 1. Delete from Local Database (Room)
        try {
            // You'll need a new DAO method for this
            val localRowsDeleted = localDao.deleteReadingsByUserIdAndArea(userId, areaOffice)
            Log.d("MeterReadingRepo", "Locally deleted $localRowsDeleted readings for User ID: $userId, Area: $areaOffice.")
        } catch (e: Exception) {
            Log.e("MeterReadingRepo", "Error deleting local readings for User ID: $userId, Area: $areaOffice.", e)
            // Decide if you want to proceed with Firestore deletion or return failure
            // For this example, we'll log and continue, but you might return Result.failure(e)
        }

        // 2. Delete from Firestore
        return try {
            val querySnapshot = readingsCollection
                .whereEqualTo("readByUserId", userId)
                .whereEqualTo("serviceAddress", areaOffice)
                .get()
                .await()

            if (querySnapshot.isEmpty) {
                Log.d("MeterReadingRepo", "No Firestore readings found for User ID: $userId, Area: $areaOffice to delete.")
                return Result.success(Unit) // Nothing to delete
            }

            val batch: WriteBatch = firestore.batch()
            querySnapshot.documents.forEach { document ->
                batch.delete(document.reference)
            }
            batch.commit().await()
            Log.d("MeterReadingRepo", "Successfully deleted ${querySnapshot.size()} Firestore readings for User ID: $userId, Area: $areaOffice.")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("MeterReadingRepo", "Error deleting Firestore readings for User ID: $userId, Area: $areaOffice.", e)
            Result.failure(e)
        }
    }
}