package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.meterreading.toEntity
import com.example.watermeterreader.room.meterreading.toMeterReading
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.MeterReading
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import com.google.firebase.firestore.Query
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.sql.Timestamp
import java.util.UUID
@Singleton
class MeterReadingRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    val meterReadingDao: MeterReadingDao,
    private val context: Context
) {
    private val readingsCollection = firestore.collection("meterReadings")
    internal val consumersCollection = firestore.collection("consumers")

    private var lastLocalDeletedCount = 0
    private var lastFirestoreDeletedCount = 0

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

        val readingDataWithAddress = meterReadingData.copy(
            serviceAddress = consumer.serviceAddress,
            readByUserId = meterReadingData.readByUserId
        )
        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            .format(readingDataWithAddress.readingDate.toDate())
        val localReading = readingDataWithAddress.toEntity(consumer, billingPeriod)

        // Check for potential duplicate in Firestore
        if (NetworkUtils.isNetworkAvailable(context)) {
            try {
                val recentReadings = readingsCollection
                    .whereEqualTo("consumerAccountNumber", readingDataWithAddress.consumerAccountNumber)
                    .whereEqualTo("presentReading", readingDataWithAddress.presentReading)
                    .whereGreaterThan("readingDate", Timestamp(readingDataWithAddress.readingDate.toDate().time - 60_000)) // Within 1 minute
                    .get()
                    .await()
                if (!recentReadings.isEmpty) {
                    Log.w("MeterReadingRepository", "Duplicate reading detected for consumer ${consumerDocumentId}, reading ${readingDataWithAddress.presentReading}")
                    val existingReading = recentReadings.documents.first().toObject(MeterReadingData::class.java)
                    return Result.success(existingReading!!)
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error checking for duplicates in Firestore", e)
            }
        }

        // Save to local database
        withContext(NonCancellable) {
            meterReadingDao.insert(localReading)
        }

        // Save to Firestore if online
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

                // Mark local reading as synced
                withContext(NonCancellable) {
                    meterReadingDao.markReadingAsSynced(localReading.meterSerial, savedDataFromFirestore.readingID)
                }
                Log.d("MeterReadingRepository", "Reading saved locally and synced to Firestore: ${savedDataFromFirestore.readingID}")
                return Result.success(savedDataFromFirestore)
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Saved locally, but Firestore sync failed. Will sync later.", e)
            }
        }
        Log.d("MeterReadingRepository", "Saved locally, network unavailable. Reading ID: ${localReading.readingID}")
        return Result.success(readingDataWithAddress.copy(readingID = ""))
    }

    suspend fun cleanDuplicateReadings() {
        try {
            val querySnapshot = readingsCollection.get().await()
            val readings = querySnapshot.toObjects(MeterReadingData::class.java)
            val groupedByKey = readings.groupBy {
                "${it.consumerAccountNumber}-${it.presentReading}-${it.readingDate.seconds / 60}" // Group by minute
            }

            val batch = firestore.batch()
            var deletedCount = 0
            groupedByKey.forEach { (_, group) ->
                if (group.size > 1) {
                    // Keep the reading with the latest readingID (most recent Firestore document)
                    val keep = group.maxByOrNull { it.readingID }!!
                    group.filter { it.readingID != keep.readingID }.forEach { duplicate ->
                        batch.delete(readingsCollection.document(duplicate.readingID))
                        deletedCount++
                    }
                }
            }
            if (deletedCount > 0) {
                batch.commit().await()
                Log.d("MeterReadingRepository", "Deleted $deletedCount duplicate readings from Firestore")
            } else {
                Log.d("MeterReadingRepository", "No duplicate readings found")
            }
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error cleaning duplicate readings", e)
        }
    }

    suspend fun getReadingsForConsumer(consumerAccountNumber: String): Result<List<MeterReadingData>> {
        return try {
            // Try local database first
            val localConsumerReadings = meterReadingDao.getReadingsForConsumerAccount(consumerAccountNumber)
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
                        meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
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
                meterReadingDao.getAllReadingsByArea(userAreaOffice!!).first()
            } else {
                Log.d("MeterReadingRepository", "Fetching all local readings")
                meterReadingDao.getAllReadings().first()
            }
            localReadings = readingsFlow
                .filter { it.serviceAddress.isNotEmpty() } // Exclude invalid readings
                .map { it.toMeterReadingData() }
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
                    .filter { it.serviceAddress.isNotEmpty() } // Exclude invalid readings

                // Cache Firestore results locally
                firestoreReadings.forEach { reading ->
                    val consumer = consumersCollection.document(reading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(reading.readingDate.toDate())
                        meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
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
            Result.success(emptyList())
        }
    }

    suspend fun fixInvalidReadings(userId: String, areaOffice: String) {
        // Fix Firestore readings
        try {
            val querySnapshot = readingsCollection.get().await()
            val batch = firestore.batch()
            var fixedCount = 0
            querySnapshot.documents.forEach { document ->
                val reading = document.toObject(MeterReadingData::class.java)
                if (reading != null &&
                    (reading.readByUserId != userId || reading.serviceAddress.isEmpty())) {
                    val consumer = consumersCollection.document(reading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        batch.update(
                            document.reference,
                            mapOf(
                                "readByUserId" to userId,
                                "serviceAddress" to consumer.serviceAddress
                            )
                        )
                        fixedCount++
                    }
                }
            }
            if (fixedCount > 0) {
                batch.commit().await()
                Log.d("MeterReadingRepo", "Fixed $fixedCount invalid Firestore readings for User ID: $userId, Area: $areaOffice")
            } else {
                Log.d("MeterReadingRepo", "No invalid Firestore readings found for User ID: $userId, Area: $areaOffice")
            }
        } catch (e: Exception) {
            Log.e("MeterReadingRepo", "Error fixing Firestore readings", e)
        }

        // Fix Room readings
        try {
            val localReadings = meterReadingDao.getAllReadings().first()
            var fixedCount = 0
            localReadings.forEach { reading ->
                if (reading.readByUserId != userId || reading.serviceAddress.isEmpty()) {
                    val consumer = consumersCollection.document(reading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val updatedReading = reading.copy(
                            readByUserId = userId,
                            serviceAddress = consumer.serviceAddress
                        )
                        meterReadingDao.insert(updatedReading)
                        fixedCount++
                    }
                }
            }
            Log.d("MeterReadingRepo", "Fixed $fixedCount invalid Room readings for User ID: $userId, Area: $areaOffice")
        } catch (e: Exception) {
            Log.e("MeterReadingRepo", "Error fixing Room readings", e)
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
            val localReading = meterReadingDao.getReadingById(readingID).firstOrNull()?.toMeterReadingData()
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
                        meterReadingDao.insert(reading.toEntity(consumer, billingPeriod).copy(isSynced = true))
                        Log.d("MeterReadingRepository", "Fetched reading $readingID from Firestore and cached locally")
                        return Result.success(reading)
                    } else {
                        Log.w("MeterReadingRepository", "Consumer not found for reading $readingID")
                        return Result.failure(Exception("Consumer not found for reading $readingID"))
                    }
                } else {
                    Log.w("MeterReadingRepository", "No reading found for $readingID in Firestore")
                    return Result.failure(Exception("Reading not found for $readingID"))
                }
            } else {
                Log.w("MeterReadingRepository", "Offline and no local reading for $readingID")
                return Result.failure(Exception("No reading found for $readingID and device is offline"))
            }
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching reading $readingID", e)
            return Result.failure(e)
        }
    }

    suspend fun deleteReadingsForArea(userId: String, areaOffice: String): Result<Unit> {
        if (areaOffice.isBlank()) {
            Log.w("MeterReadingRepo", "Area Office is blank. Cannot delete readings.")
            return Result.failure(IllegalArgumentException("Area Office must be provided."))
        }

        Log.d("MeterReadingRepo", "Deleting readings for Area: $areaOffice")
        lastLocalDeletedCount = 0
        lastFirestoreDeletedCount = 0
        var operationError: Exception? = null

        // 1. Delete from Local Database (Room)
        try {
            val localReadings = meterReadingDao.getAllReadingsByArea(areaOffice).first()
            localReadings.forEach { reading ->
                Log.d("MeterReadingRepo", "Local reading considered: ID=${reading.readingID}, UserID=${reading.readByUserId}, Address=${reading.serviceAddress}")
            }
            lastLocalDeletedCount = meterReadingDao.deleteReadingsByArea(areaOffice)
            Log.d("MeterReadingRepo", "Deleted $lastLocalDeletedCount local readings for Area: $areaOffice")
        } catch (e: Exception) {
            Log.e("MeterReadingRepo", "Error deleting local readings for Area: $areaOffice", e)
            operationError = e
        }

        // 2. Delete from Firestore (if no prior error and online)
        if (operationError == null && NetworkUtils.isNetworkAvailable(context)) {
            try {
                val querySnapshot = readingsCollection.get().await()
                if (querySnapshot.isEmpty) {
                    Log.d("MeterReadingRepo", "No Firestore readings found")
                } else {
                    val batch = firestore.batch()
                    var matchingReadings = 0
                    querySnapshot.documents.forEach { document ->
                        val reading = document.toObject(MeterReadingData::class.java)
                        Log.d("MeterReadingRepo", "Firestore reading considered: ID=${reading?.readingID}, UserID=${reading?.readByUserId}, Address=${reading?.serviceAddress}")
                        if (reading != null &&
                            (reading.serviceAddress.contains(areaOffice, ignoreCase = true) || reading.serviceAddress.isEmpty())
                        ) {
                            batch.delete(document.reference)
                            matchingReadings++
                        }
                    }

                    if (matchingReadings > 0) {
                        batch.commit().await()
                        lastFirestoreDeletedCount = matchingReadings
                        Log.d("MeterReadingRepo", "Deleted $lastFirestoreDeletedCount Firestore readings for Area: $areaOffice")
                    } else {
                        Log.d("MeterReadingRepo", "No Firestore readings matched Area: $areaOffice")
                    }
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepo", "Error deleting Firestore readings for Area: $areaOffice", e)
                operationError = e
            }
        } else if (operationError == null && !NetworkUtils.isNetworkAvailable(context)) {
            Log.w("MeterReadingRepo", "Device offline. Local deletion ($lastLocalDeletedCount rows) completed, but Firestore deletion skipped for Area: $areaOffice")
        }

        // 3. Return Result
        return if (operationError != null) {
            Log.e("MeterReadingRepo", "Deletion failed for Area: $areaOffice. Error: ${operationError.message}")
            Result.failure(operationError)
        } else {
            Log.d("MeterReadingRepo", "Deletion completed. Local rows deleted: $lastLocalDeletedCount, Firestore rows deleted: $lastFirestoreDeletedCount for Area: $areaOffice")
            Result.success(Unit)
        }
    }

    fun getDeletedCount(): Int {
        return lastLocalDeletedCount + lastFirestoreDeletedCount
    }

    suspend fun syncLocalReadings() {
        if (NetworkUtils.isNetworkAvailable(context)) {
            try {
                val unsyncedReadings = meterReadingDao.getUnsyncedReadings().first()
                unsyncedReadings.forEach { localReading ->
                    val consumer = consumersCollection.document(localReading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val readingData = localReading.toMeterReadingData()
                        // Check for duplicates in Firestore
                        val recentReadings = readingsCollection
                            .whereEqualTo("consumerAccountNumber", readingData.consumerAccountNumber)
                            .whereEqualTo("presentReading", readingData.presentReading)
                            .whereGreaterThan("readingDate", Timestamp(readingData.readingDate.toDate().time - 60_000))
                            .get()
                            .await()
                        if (!recentReadings.isEmpty) {
                            Log.w("MeterReadingRepository", "Skipping sync for duplicate reading: ${readingData.consumerAccountNumber}, ${readingData.presentReading}")
                            meterReadingDao.markReadingAsSynced(localReading.meterSerial, recentReadings.documents.first().id)
                            return@forEach
                        }

                        val newReadingRef = readingsCollection.document()
                        val finalReadingData = readingData.copy(readingID = newReadingRef.id)
                        firestore.runTransaction { transaction ->
                            transaction.set(newReadingRef, finalReadingData)
                            transaction.update(
                                consumersCollection.document(localReading.consumerAccountNumber),
                                mapOf(
                                    "lastRecordedReading" to finalReadingData.presentReading,
                                    "lastReadingDate" to finalReadingData.readingDate
                                )
                            )
                        }.await()
                        meterReadingDao.markReadingAsSynced(localReading.meterSerial, newReadingRef.id)
                        Log.d("MeterReadingRepository", "Synced local reading ${newReadingRef.id}")
                    }
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error syncing local readings", e)
            }
        }
    }
    suspend fun fetchReadingById(readingID: String): MeterReading? {
        Log.d("MeterReadingRepository", "Fetching reading with ID: $readingID")
        // Check local database first
        val localReading = meterReadingDao.getReadingById(readingID).firstOrNull()
        if (localReading != null) {
            Log.d("MeterReadingRepository", "Found local reading for ID: $readingID")
            return localReading.toMeterReading()
        } else {
            Log.d("MeterReadingRepository", "No local reading for ID: $readingID, fetching from Firestore")
        }

        // Fetch from Firestore
        return try {
            val document = firestore.collection("meterReadings")
                .document(readingID)
                .get()
                .await()
            if (document.exists()) {
                val reading = document.toObject(MeterReading::class.java)
                Log.d("MeterReadingRepository", "Found Firestore reading for ID: $readingID")
                reading
            } else {
                Log.e("MeterReadingRepository", "No reading found for ID: $readingID in Firestore")
                null
            }
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching reading for ID: $readingID from Firestore: ${e.message}")
            null
        }
    }
}