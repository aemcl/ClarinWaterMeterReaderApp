package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.meterreading.toEntity
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.sql.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeterReadingRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    val meterReadingDao: MeterReadingDao,
    private val context: Context,
    private val consumerRepository: ConsumerRepository // Inject ConsumerRepository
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
        val consumerSnapshot = consumersCollection.document(consumerDocumentId).get().await()
        val consumer = consumerSnapshot.toObject(Consumer::class.java)

        if (consumer == null) {
            Log.e("MeterReadingRepository", "Consumer not found for document ID: $consumerDocumentId")
            return Result.failure(Exception("Consumer not found for $consumerDocumentId"))
        }

        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            .format(meterReadingData.readingDate.toDate())

        val localGeneratedReadingId = UUID.randomUUID().toString()

        val readingDataWithTempIdAndAddress = meterReadingData.copy(
            readingID = localGeneratedReadingId,
            serviceAddress = meterReadingData.serviceAddress.ifEmpty { consumer.serviceAddress },
            readByUserId = meterReadingData.readByUserId
        )
        val localReadingEntity = readingDataWithTempIdAndAddress.toEntity(consumer, billingPeriod, isSyncedStatus = false, localIdToUse = localGeneratedReadingId)

        try {
            withContext(NonCancellable) {
                meterReadingDao.insert(localReadingEntity)
                Log.d("MeterReadingRepository", "Reading saved locally with temp ID: $localGeneratedReadingId")
            }
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error saving reading locally", e)
            return Result.failure(e)
        }

        if (NetworkUtils.isNetworkAvailable(context)) {
            try {
                val recentReadings = readingsCollection
                    .whereEqualTo("consumerAccountNumber", readingDataWithTempIdAndAddress.consumerAccountNumber)
                    .whereEqualTo("presentReading", readingDataWithTempIdAndAddress.presentReading)
                    .whereGreaterThan("readingDate", Timestamp(readingDataWithTempIdAndAddress.readingDate.toDate().time - 60_000))
                    .whereLessThanOrEqualTo("readingDate", Timestamp(readingDataWithTempIdAndAddress.readingDate.toDate().time + 300_000))
                    .limit(1)
                    .get()
                    .await()

                if (!recentReadings.isEmpty) {
                    val existingFirestoreReading = recentReadings.documents.first().toObject(MeterReadingData::class.java)
                    if (existingFirestoreReading != null) {
                        Log.w("MeterReadingRepository", "Duplicate reading detected in Firestore during save: ${existingFirestoreReading.readingID}. Updating local to match.")
                        withContext(NonCancellable) {
                            meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, existingFirestoreReading.readingID)
                        }
                        // Refresh consumer data
                        consumerRepository.refreshConsumerAfterSync(consumerDocumentId)
                        return Result.success(existingFirestoreReading)
                    }
                }
                val firestoreReadingId = readingsCollection.document().id
                val finalReadingDataForFirestore = readingDataWithTempIdAndAddress.copy(readingID = firestoreReadingId)

                firestore.runTransaction { transaction ->
                    val newReadingRef = readingsCollection.document(firestoreReadingId)
                    transaction.set(newReadingRef, finalReadingDataForFirestore)
                    transaction.update(
                        consumersCollection.document(consumerDocumentId),
                        mapOf(
                            "lastRecordedReading" to newLastRecordedReadingForConsumer,
                            "lastReadingDate" to finalReadingDataForFirestore.readingDate
                        )
                    )
                }.await()

                withContext(NonCancellable) {
                    meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, firestoreReadingId)
                }
                // Refresh consumer data
                consumerRepository.refreshConsumerAfterSync(consumerDocumentId)
                Log.d("MeterReadingRepository", "Reading saved to Firestore: $firestoreReadingId and local record updated.")
                return Result.success(finalReadingDataForFirestore)

            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), but Firestore sync failed during save. Will sync later.", e)
                return Result.success(readingDataWithTempIdAndAddress)
            }
        } else {
            Log.d("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), network unavailable.")
            return Result.success(readingDataWithTempIdAndAddress)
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

            // Fetch from Firestore with appropriate source
            val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
            Log.d("MeterReadingRepository", "No local readings for $consumerAccountNumber, fetching from Firestore with source: $source")
            val querySnapshot = readingsCollection
                .whereEqualTo("consumerAccountNumber", consumerAccountNumber)
                .orderBy("readingDate", Query.Direction.DESCENDING)
                .get(source)
                .await()
            val firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)

            // Cache Firestore results locally if online
            if (source == Source.DEFAULT) {
                firestoreReadings.forEach { reading ->
                    val consumer = consumersCollection.document(consumerAccountNumber).get(Source.DEFAULT).await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(reading.readingDate.toDate())
                        withContext(NonCancellable) {
                            meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
                            // Refresh consumer data
                            consumerRepository.refreshConsumerAfterSync(consumerAccountNumber)
                        }
                    }
                }
                Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} readings for $consumerAccountNumber from Firestore")
            }
            Result.success(firestoreReadings)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching readings for $consumerAccountNumber", e)
            Result.failure(e)
        }
    }

    suspend fun getReadingById(readingID: String): Result<MeterReadingData> {
        return try {
            // Always try local database first
            val localReadingEntity = meterReadingDao.getReadingById(readingID).firstOrNull()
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
                    val consumer = consumersCollection.document(firestoreReading.consumerAccountNumber).get().await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(firestoreReading.readingDate.toDate())
                        withContext(NonCancellable) {
                            meterReadingDao.insert(firestoreReading.toEntity(consumer, billingPeriod, isSyncedStatus = true, localIdToUse = firestoreReading.readingID))
                            // Refresh consumer data
                            consumerRepository.refreshConsumerAfterSync(firestoreReading.consumerAccountNumber)
                        }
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

    suspend fun getAllReadings(userAreaOffice: String? = null, pageSize: Int = 50, page: Int = 0): Result<List<MeterReadingData>> {
        val isAreaSpecific = !userAreaOffice.isNullOrBlank()
        var localReadings: List<MeterReadingData> = emptyList()
        var localError: Exception? = null

        try {
            val readingsFlow = if (isAreaSpecific) {
                Log.d("MeterReadingRepository", "Fetching local readings for area: $userAreaOffice")
                meterReadingDao.getAllReadingsByArea(userAreaOffice, pageSize, page * pageSize).first()
            } else {
                Log.d("MeterReadingRepository", "Fetching all local readings")
                meterReadingDao.getAllReadings(pageSize, page * pageSize).first()
            }
            localReadings = readingsFlow
                .filter { it.serviceAddress.isNotEmpty() }
                .map { it.toMeterReadingData() }
            Log.d("MeterReadingRepository", "Fetched ${localReadings.size} readings from local DB (Area: ${userAreaOffice ?: "All"})")
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "Error fetching readings from local DB", e)
            localError = e
        }

        var firestoreReadings: List<MeterReadingData> = emptyList()
        if (NetworkUtils.isNetworkAvailable(context)) {
            try {
                val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
                Log.d("MeterReadingRepository", "Fetching from Firestore with source: $source")
                val query = if (isAreaSpecific) {
                    readingsCollection
                        .whereEqualTo("serviceAddress", userAreaOffice)
                        .orderBy("readingDate", Query.Direction.DESCENDING)
                        .limit(pageSize.toLong())
                        .startAfter(page * pageSize)
                } else {
                    readingsCollection
                        .orderBy("readingDate", Query.Direction.DESCENDING)
                        .limit(pageSize.toLong())
                        .startAfter(page * pageSize)
                }
                val querySnapshot = query.get(source).await()
                firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)
                    .filter { it.serviceAddress.isNotEmpty() }

                if (source == Source.DEFAULT) {
                    firestoreReadings.forEach { reading ->
                        val consumer = consumersCollection.document(reading.consumerAccountNumber).get(Source.DEFAULT).await()
                            .toObject(Consumer::class.java)
                        if (consumer != null) {
                            val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                                .format(reading.readingDate.toDate())
                            withContext(NonCancellable) {
                                meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
                                // Refresh consumer data
                                consumerRepository.refreshConsumerAfterSync(reading.consumerAccountNumber)
                            }
                        }
                    }
                    Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} readings from Firestore")
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error fetching readings from Firestore", e)
            }
        }

        val combinedReadings = (localReadings + firestoreReadings)
            .distinctBy {
                it.readingID.takeIf { id -> id.isNotEmpty() }
                    ?: "${it.consumerAccountNumber}-${it.serviceAddress}-${it.readingDate.seconds}-${it.presentReading}"
            }
            .sortedByDescending { it.readingDate }
        return if (combinedReadings.isNotEmpty() || localReadings.isNotEmpty()) {
            Result.success(combinedReadings)
        } else if (localError != null) {
            Result.failure(localError)
        } else {
            Result.success(emptyList())
        }
    }

    suspend fun syncLocalReadings(): Result<Pair<Int, Int>> {
        if (!NetworkUtils.isNetworkAvailable(context)) {
            Log.i("MeterReadingRepository", "Sync attempt skipped: Network unavailable.")
            return Result.success(0 to 0)
        }
        var successfulSyncs = 0
        var failedSyncs = 0
        try {
            val unsyncedEntities = meterReadingDao.getUnsyncedReadingsList()
            if (unsyncedEntities.isEmpty()) {
                Log.d("MeterReadingRepository", "No local readings to sync.")
                return Result.success(0 to 0)
            }
            Log.d("MeterReadingRepository", "Found ${unsyncedEntities.size} unsynced readings. Attempting sync...")
            for (localEntity in unsyncedEntities) {
                val localTemporaryId = localEntity.readingID // This is the UUID
                val readingDataToSync = localEntity.toMeterReadingData()
                try {
                    val firestoreDuplicateQuery = readingsCollection
                        .whereEqualTo("consumerAccountNumber", readingDataToSync.consumerAccountNumber)
                        .whereEqualTo("presentReading", readingDataToSync.presentReading)
                        .whereEqualTo("readingDate", readingDataToSync.readingDate)
                        .limit(1)
                        .get()
                        .await()

                    if (!firestoreDuplicateQuery.isEmpty) {
                        val existingFirestoreDocId = firestoreDuplicateQuery.documents.first().id
                        Log.w("MeterReadingRepository", "Duplicate found in Firestore (ID: $existingFirestoreDocId) for local reading (temp ID: $localTemporaryId). Updating local status.")
                        withContext(NonCancellable) {
                            meterReadingDao.updateIdAndMarkAsSynced(localTemporaryId, existingFirestoreDocId)
                        }
                        // Refresh consumer data
                        consumerRepository.refreshConsumerAfterSync(readingDataToSync.consumerAccountNumber)
                        successfulSyncs++
                        continue
                    }
                    // Upload to Firestore
                    val firestoreNewDocRef = readingsCollection.document()
                    val firestoreGeneratedId = firestoreNewDocRef.id
                    val finalReadingForFirestore = readingDataToSync.copy(readingID = firestoreGeneratedId)

                    firestore.runTransaction { transaction ->
                        transaction.set(firestoreNewDocRef, finalReadingForFirestore)
                        transaction.update(
                            consumersCollection.document(finalReadingForFirestore.consumerAccountNumber),
                            mapOf(
                                "lastRecordedReading" to finalReadingForFirestore.presentReading,
                                "lastReadingDate" to finalReadingForFirestore.readingDate
                            )
                        )
                    }.await()
                    withContext(NonCancellable) {
                        meterReadingDao.updateIdAndMarkAsSynced(localTemporaryId, firestoreGeneratedId)
                    }
                    // Refresh consumer data
                    consumerRepository.refreshConsumerAfterSync(finalReadingForFirestore.consumerAccountNumber)
                    successfulSyncs++
                    Log.d("MeterReadingRepository", "Synced local reading (Old temp ID: $localTemporaryId, New Firestore ID: $firestoreGeneratedId)")

                } catch (syncSingleError: Exception) {
                    failedSyncs++
                    Log.e("MeterReadingRepository", "Error syncing reading with temp ID $localTemporaryId", syncSingleError)
                }
            }
            Log.d("MeterReadingRepository", "Sync process finished. Successful: $successfulSyncs, Failed: $failedSyncs")
            return Result.success(successfulSyncs to failedSyncs)
        } catch (e: Exception) {
            Log.e("MeterReadingRepository", "General error during syncLocalReadings", e)
            return Result.failure(e)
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
                        withContext(NonCancellable) {
                            meterReadingDao.insert(updatedReading)
                        }
                        fixedCount++
                    }
                }
            }
            Log.d("MeterReadingRepo", "Fixed $fixedCount invalid Room readings for User ID: $userId, Area: $areaOffice")
        } catch (e: Exception) {
            Log.e("MeterReadingRepo", "Error fixing Room readings", e)
        }
    }

    suspend fun cleanDuplicateReadings() {
        try {
            val querySnapshot = readingsCollection.get().await()
            val readings = querySnapshot.toObjects(MeterReadingData::class.java)
            val groupedByKey = readings.groupBy {
                "${it.consumerAccountNumber}-${it.presentReading}-${it.readingDate.seconds / 60}"
            }
            val batch = firestore.batch()
            var deletedCount = 0
            groupedByKey.forEach { (_, group) ->
                if (group.size > 1) {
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

    // Expose unsynced readings list for ViewModel
    suspend fun getUnsyncedReadingsList(): List<MeterReadingData> {
        return meterReadingDao.getUnsyncedReadingsList().map { it.toMeterReadingData() }
    }
}