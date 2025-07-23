package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.size
import androidx.compose.ui.autofill.ContentDataType.Companion.Date
import androidx.compose.ui.geometry.isEmpty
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
        consumerDocumentId: String, // This is consumerAccountNumber
        newLastRecordedReadingForConsumer: Int
    ): Result<MeterReadingData> {
        // Fetch consumer details (you might already have this in the ViewModel)
        // For simplicity, let's assume consumer data is needed for serviceAddress.
        val consumerSnapshot = consumersCollection.document(consumerDocumentId).get().await()
        val consumer = consumerSnapshot.toObject(Consumer::class.java)

        if (consumer == null) {
            Log.e("MeterReadingRepository", "Consumer not found for document ID: $consumerDocumentId")
            return Result.failure(Exception("Consumer not found for $consumerDocumentId"))
        }

        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            .format(meterReadingData.readingDate.toDate())

        // Generate a local UUID for the reading. This will be its ID in Room initially.
        val localGeneratedReadingId = UUID.randomUUID().toString()

        val readingDataWithTempIdAndAddress = meterReadingData.copy(
            readingID = localGeneratedReadingId, // Assign local UUID
            serviceAddress = meterReadingData.serviceAddress.ifEmpty { consumer.serviceAddress },
            readByUserId = meterReadingData.readByUserId // Ensure this is set
        )

        // Convert to Room Entity, explicitly mark as not synced
        val localReadingEntity = readingDataWithTempIdAndAddress.toEntity(consumer, billingPeriod, isSyncedStatus = false, localIdToUse = localGeneratedReadingId)

        // Always save to local database first
        try {
            withContext(NonCancellable) {
                meterReadingDao.insert(localReadingEntity)
                Log.d("MeterReadingRepository", "Reading saved locally with temp ID: $localGeneratedReadingId")
            }
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error saving reading locally", e)
            return Result.failure(e) // Fail if local save fails
        }


        // Attempt to save to Firestore if online
        if (NetworkUtils.isNetworkAvailable(context)) {
            try {
                // Duplicate check in Firestore (optional here if sync worker handles it more robustly)
                val recentReadings = readingsCollection
                    .whereEqualTo("consumerAccountNumber", readingDataWithTempIdAndAddress.consumerAccountNumber)
                    .whereEqualTo("presentReading", readingDataWithTempIdAndAddress.presentReading)
                    .whereGreaterThan("readingDate", Timestamp(readingDataWithTempIdAndAddress.readingDate.toDate().time - 60_000)) // Within 1 minute
                    .whereLessThanOrEqualTo("readingDate", Timestamp(readingDataWithTempIdAndAddress.readingDate.toDate().time + 300_000))
                    .limit(1)
                    .get()
                    .await()

                if (!recentReadings.isEmpty) {
                    val existingFirestoreReading = recentReadings.documents.first().toObject(MeterReadingData::class.java)
                    if (existingFirestoreReading != null) {
                        Log.w("MeterReadingRepository", "Duplicate reading detected in Firestore during save: ${existingFirestoreReading.readingID}. Updating local to match.")
                        // Update local with Firestore ID and mark as synced
                        withContext(NonCancellable) {
                            meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, existingFirestoreReading.readingID)
                        }
                        return Result.success(existingFirestoreReading) // Return the existing Firestore data
                    }
                }

                // No duplicate, proceed with Firestore transaction
                val firestoreReadingId = readingsCollection.document().id // Generate Firestore ID
                val finalReadingDataForFirestore = readingDataWithTempIdAndAddress.copy(readingID = firestoreReadingId)

                firestore.runTransaction { transaction ->
                    val newReadingRef = readingsCollection.document(firestoreReadingId) // Use the generated ID
                    transaction.set(newReadingRef, finalReadingDataForFirestore)
                    transaction.update(
                        consumersCollection.document(consumerDocumentId),
                        mapOf(
                            "lastRecordedReading" to newLastRecordedReadingForConsumer,
                            "lastReadingDate" to finalReadingDataForFirestore.readingDate
                        )
                    )
                }.await()

                // Update local reading with Firestore ID and mark as synced
                withContext(NonCancellable) {
                    meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, firestoreReadingId)
                }
                Log.d("MeterReadingRepository", "Reading saved to Firestore: $firestoreReadingId and local record updated.")
                return Result.success(finalReadingDataForFirestore) // Return data with Firestore ID

            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), but Firestore sync failed during save. Will sync later.", e)
                // Return the data with the local temporary ID, the UI can indicate "pending sync"
                return Result.success(readingDataWithTempIdAndAddress)
            }
        } else {
            // Offline: Already saved locally with temp ID.
            Log.d("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), network unavailable.")
            // Return the data with the local temporary ID
            return Result.success(readingDataWithTempIdAndAddress)
        }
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
            // Always try local database first, it might have the synced version
            val localReadingEntity = meterReadingDao.getReadingById(readingID).firstOrNull() // Use Flow.firstOrNull()
            if (localReadingEntity != null) {
                Log.d("MeterReadingRepository", "Fetched reading $readingID from local DB. Synced: ${localReadingEntity.isSynced}")
                return Result.success(localReadingEntity.toMeterReadingData())
            }

            // If not found locally and online, try Firestore
            if (NetworkUtils.isNetworkAvailable(context)) {
                Log.d("MeterReadingRepository", "No local reading for $readingID, fetching from Firestore")
                val documentSnapshot = readingsCollection.document(readingID).get().await()
                val firestoreReading = documentSnapshot.toObject(MeterReadingData::class.java)

                if (firestoreReading != null) {
                    // Cache it locally with correct sync status and ID
                    val consumer = consumersCollection.document(firestoreReading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(firestoreReading.readingDate.toDate())
                        // Use the Firestore ID, and mark as synced
                        val entityToCache = firestoreReading.toEntity(consumer, billingPeriod, isSyncedStatus = true, localIdToUse = firestoreReading.readingID)
                        meterReadingDao.insert(entityToCache)
                        Log.d("MeterReadingRepository", "Fetched reading $readingID from Firestore and cached locally.")
                    }
                    return Result.success(firestoreReading)
                } else {
                    Log.w("MeterReadingRepository", "No reading found for $readingID in Firestore.")
                    return Result.failure(Exception("Reading not found for $readingID"))
                }
            } else {
                Log.w("MeterReadingRepository", "Offline and no local reading for $readingID")
                return Result.failure(Exception("Reading $readingID not found locally and device is offline"))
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

    suspend fun syncLocalReadings(): Result<Pair<Int, Int>> { // Returns Pair<SyncedCount, FailedCount>
        if (!NetworkUtils.isNetworkAvailable(context)) {
            Log.i("MeterReadingRepository", "Sync attempt skipped: Network unavailable.")
            return Result.success(0 to 0)
        }

        var successfulSyncs = 0
        var failedSyncs = 0
        try {
            // Get all unsynced readings from Room
            val unsyncedEntities = meterReadingDao.getUnsyncedReadingsList() // Use non-Flow version for worker

            if (unsyncedEntities.isEmpty()) {
                Log.d("MeterReadingRepository", "No local readings to sync.")
                return Result.success(0 to 0)
            }

            Log.d("MeterReadingRepository", "Found ${unsyncedEntities.size} unsynced readings. Attempting sync...")

            for (localEntity in unsyncedEntities) {
                val localTemporaryId = localEntity.readingID // This is the UUID
                val readingDataToSync = localEntity.toMeterReadingData()

                try {
                    // Optional: More robust duplicate check in Firestore before uploading
                    // This helps avoid creating duplicates if a previous sync attempt partially succeeded
                    // or if the same reading was somehow created on another device.
                    val firestoreDuplicateQuery = readingsCollection
                        .whereEqualTo("consumerAccountNumber", readingDataToSync.consumerAccountNumber)
                        .whereEqualTo("presentReading", readingDataToSync.presentReading)
                        // Be careful with exact timestamp matching across devices/saves.
                        // A small window or comparing only date part might be better for duplicates.
                        .whereEqualTo("readingDate", readingDataToSync.readingDate)
                        .limit(1)
                        .get()
                        .await()

                    if (!firestoreDuplicateQuery.isEmpty) {
                        val existingFirestoreDocId = firestoreDuplicateQuery.documents.first().id
                        Log.w("MeterReadingRepository", "Duplicate found in Firestore (ID: $existingFirestoreDocId) for local reading (temp ID: $localTemporaryId). Updating local status.")
                        meterReadingDao.updateIdAndMarkAsSynced(localTemporaryId, existingFirestoreDocId)
                        successfulSyncs++
                        continue // Move to the next reading
                    }

                    // Upload to Firestore
                    val firestoreNewDocRef = readingsCollection.document()
                    val firestoreGeneratedId = firestoreNewDocRef.id
                    val finalReadingForFirestore = readingDataToSync.copy(readingID = firestoreGeneratedId)

                    // Firestore Transaction
                    firestore.runTransaction { transaction ->
                        transaction.set(firestoreNewDocRef, finalReadingForFirestore)
                        // Also update the consumer's last reading details in Firestore
                        transaction.update(
                            consumersCollection.document(finalReadingForFirestore.consumerAccountNumber),
                            mapOf(
                                "lastRecordedReading" to finalReadingForFirestore.presentReading,
                                "lastReadingDate" to finalReadingForFirestore.readingDate
                            )
                        )
                    }.await()

                    // IMPORTANT: Update local Room entity with the new Firestore ID and mark as synced
                    meterReadingDao.updateIdAndMarkAsSynced(localTemporaryId, firestoreGeneratedId)
                    successfulSyncs++
                    Log.d("MeterReadingRepository", "Synced local reading (Old temp ID: $localTemporaryId, New Firestore ID: $firestoreGeneratedId)")

                } catch (syncSingleError: Exception) {
                    failedSyncs++
                    Log.e("MeterReadingRepository", "Error syncing reading with temp ID $localTemporaryId", syncSingleError)
                    // Decide on retry strategy for this specific item, or just log and continue
                }
            }
            Log.d("MeterReadingRepository", "Sync process finished. Successful: $successfulSyncs, Failed: $failedSyncs")
            return Result.success(successfulSyncs to failedSyncs)

        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "General error during syncLocalReadings", e)
            return Result.failure(e)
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