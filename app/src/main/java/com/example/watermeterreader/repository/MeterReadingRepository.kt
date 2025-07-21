package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.consumer.toEntity
import com.example.watermeterreader.room.meterreading.toEntity
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

@Singleton
class MeterReadingRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    val localDao: MeterReadingDao,
    private val context: Context
) {
    private val readingsCollection = firestore.collection("meterReadings")
    private val consumersCollection = firestore.collection("consumers")

    suspend fun saveReadingAndUpdateConsumer(
        meterReadingData: MeterReadingData,
        consumerDocumentId: String,
        newLastRecordedReadingForConsumer: Int
    ): Result<MeterReadingData> {
        val consumer = withContext(NonCancellable) {
            consumersCollection.document(consumerDocumentId).get().await()
                .toObject(Consumer::class.java)
        }

        if (consumer == null) {
            Log.e("MeterReadingRepository", "Consumer not found for document ID: $consumerDocumentId")
            return Result.failure(Exception("Consumer not found"))
        }

        val readingDataWithAddress = meterReadingData.copy(serviceAddress = consumer.serviceAddress)
        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            .format(meterReadingData.readingDate.toDate())
        val localReading = readingDataWithAddress.toEntity(consumer, billingPeriod)

        withContext(NonCancellable) {
            localDao.insert(localReading)
        }

        if (NetworkUtils.isNetworkAvailable(context)) {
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

                withContext(NonCancellable) {
                    localDao.markReadingAsSynced(localReading.meterSerial, savedDataFromFirestore.readingID)
                }
                Log.d("MeterReadingRepository", "Reading saved locally and synced to Firestore: ${savedDataFromFirestore.readingID}")
                return Result.success(savedDataFromFirestore)
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Saved locally, but Firestore sync failed. Will sync later.", e)
            }
        }
        return Result.success(readingDataWithAddress.copy(readingID = ""))
    }

    suspend fun getReadingsForConsumer(consumerAccountNumber: String): Result<List<MeterReadingData>> {
        return try {
            // Try local database first
            val localConsumerReadings = localDao.getReadingsForConsumerAccount(consumerAccountNumber)
                .first()
                .map { it.toMeterReadingData() }

            if (localConsumerReadings.isNotEmpty()) {
                Log.d("MeterReadingRepository", "Fetched ${localConsumerReadings.size} readings for $consumerAccountNumber from local DB")
                return Result.success(localConsumerReadings)
            }

            // Only attempt Firestore if online
            if (NetworkUtils.isNetworkAvailable(context)) {
                Log.d("MeterReadingRepository", "No local readings for $consumerAccountNumber, fetching from Firestore")
                val querySnapshot = readingsCollection
                    .whereEqualTo("consumerAccountNumber", consumerAccountNumber)
                    .orderBy("readingDate", Query.Direction.DESCENDING)
                    .get()
                    .await()
                val firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)

                // Cache Firestore results locally
                firestoreReadings.forEach { reading ->
                    val consumer = consumersCollection.document(consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(reading.readingDate.toDate())
                        localDao.insert(reading.toEntity(consumer, billingPeriod))
                    }
                }

                Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} readings for $consumerAccountNumber from Firestore")
                Result.success(firestoreReadings)
            } else {
                Log.w("MeterReadingRepository", "Offline and no local readings for $consumerAccountNumber")
                Result.success(emptyList()) // Return empty list instead of failing
            }
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching readings for $consumerAccountNumber", e)
            Result.failure(e)
        }
    }

    suspend fun getAllReadings(userAreaOffice: String? = null): Result<List<MeterReadingData>> {
        val isAreaSpecific = !userAreaOffice.isNullOrBlank()
        var localReadings: List<MeterReadingData> = emptyList()
        var localError: Exception? = null

        // 1. Fetch from Local Database
        try {
            val readingsFlow = if (isAreaSpecific) {
                Log.d("MeterReadingRepository", "Fetching local readings for area: $userAreaOffice")
                localDao.getAllReadingsByArea(userAreaOffice!!).first()
            } else {
                Log.d("MeterReadingRepository", "Fetching all local readings")
                localDao.getAllReadings().first()
            }
            localReadings = readingsFlow.map { it.toMeterReadingData() }
            Log.d("MeterReadingRepository", "Fetched ${localReadings.size} total readings from local DB for history (Area: ${userAreaOffice ?: "All"})")
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching readings from local DB (Area: ${userAreaOffice ?: "All"})", e)
            localError = e
        }

        // 2. Fetch from Firestore only if online
        var firestoreReadings: List<MeterReadingData> = emptyList()
        if (NetworkUtils.isNetworkAvailable(context)) {
            try {
                val query = if (isAreaSpecific) {
                    Log.d("MeterReadingRepository", "Fetching Firestore readings for area: $userAreaOffice")
                    readingsCollection
                        .whereEqualTo("serviceAddress", userAreaOffice)
                        .orderBy("readingDate", Query.Direction.DESCENDING)
                } else {
                    Log.d("MeterReadingRepository", "Fetching all Firestore readings")
                    readingsCollection
                        .orderBy("readingDate", Query.Direction.DESCENDING)
                }
                val querySnapshot = query.get().await()
                firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)

                // Cache Firestore results locally
                firestoreReadings.forEach { reading ->
                    val consumer = consumersCollection.document(reading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(reading.readingDate.toDate())
                        localDao.insert(reading.toEntity(consumer, billingPeriod))
                    }
                }

                Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} total readings from Firestore for history (Area: ${userAreaOffice ?: "All"})")
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error fetching readings from Firestore (Area: ${userAreaOffice ?: "All"})", e)
            }
        }

        // 3. Combine and Deduplicate Results
        val combinedReadings = (localReadings + firestoreReadings)
            .distinctBy {
                it.readingID.takeIf { id -> !id.isNullOrEmpty() }
                    ?: "${it.consumerAccountNumber}-${it.serviceAddress}-${it.readingDate.seconds}-${it.presentReading}"
            }
            .sortedByDescending { it.readingDate }

        Log.d("MeterReadingRepository", "Combined total unique readings for history (Area: ${userAreaOffice ?: "All"}): ${combinedReadings.size}")

        return if (combinedReadings.isNotEmpty() || localReadings.isNotEmpty()) {
            Result.success(combinedReadings)
        } else {
            Result.success(emptyList()) // Return empty list if offline and no local data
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

    suspend fun getReadingById(readingID: String): Result<MeterReadingData> {
        return try {
            // Try local database first
            val localReading = localDao.getReadingById(readingID).firstOrNull()?.toMeterReadingData()
            if (localReading != null) {
                Log.d("MeterReadingRepository", "Fetched reading $readingID from local DB")
                return Result.success(localReading)
            }

            // Only attempt Firestore if online
            if (NetworkUtils.isNetworkAvailable(context)) {
                Log.d("MeterReadingRepository", "No local reading for $readingID, fetching from Firestore")
                val documentSnapshot = readingsCollection.document(readingID).get().await()
                val reading = documentSnapshot.toObject(MeterReadingData::class.java)
                if (reading != null) {
                    val consumer = consumersCollection.document(reading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(reading.readingDate.toDate())
                        localDao.insert(reading.toEntity(consumer, billingPeriod).copy(isSynced = true))
                    }
                    Log.d("MeterReadingRepository", "Fetched reading $readingID from Firestore")
                    return Result.success(reading)
                }
            }

            Log.w("MeterReadingRepository", "No reading found for $readingID")
            Result.failure(Exception("Reading not found"))
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching reading $readingID", e)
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