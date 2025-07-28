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
import kotlinx.coroutines.Dispatchers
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
    internal val context: Context,
    private val consumerRepository: ConsumerRepository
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
        return withContext(Dispatchers.IO) {
            val consumerSnapshot = consumersCollection.document(consumerDocumentId).get(Source.CACHE).await()
            val consumer = consumerSnapshot.toObject(Consumer::class.java)

            if (consumer == null) {
                Log.e("MeterReadingRepository", "Consumer not found for document ID: $consumerDocumentId")
                return@withContext Result.failure(Exception("Consumer not found for $consumerDocumentId"))
            }

            // Validate consumer serviceAddress
            if (consumer.serviceAddress.isBlank()) {
                Log.e("MeterReadingRepository", "Consumer $consumerDocumentId has empty serviceAddress")
                return@withContext Result.failure(Exception("Consumer service address is empty"))
            }

            val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                .format(meterReadingData.readingDate.toDate())

            val localGeneratedReadingId = UUID.randomUUID().toString()

            // Use meterReadingData.serviceAddress if non-empty, else consumer.serviceAddress
            val readingDataWithTempIdAndAddress = meterReadingData.copy(
                readingID = localGeneratedReadingId,
                serviceAddress = meterReadingData.serviceAddress.ifEmpty { consumer.serviceAddress },
                readByUserId = meterReadingData.readByUserId
            )
            Log.d("MeterReadingRepository", "Saving reading with serviceAddress: ${readingDataWithTempIdAndAddress.serviceAddress}, readByUserId: ${readingDataWithTempIdAndAddress.readByUserId}")

            val localReadingEntity = readingDataWithTempIdAndAddress.toEntity(
                consumer = consumer,
                billingPeriod = billingPeriod,
                isSyncedStatus = false,
                localIdToUse = localGeneratedReadingId
            )

            try {
                withContext(NonCancellable) {
                    meterReadingDao.insert(localReadingEntity)
                    Log.d("MeterReadingRepository", "Reading saved locally with temp ID: $localGeneratedReadingId")
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error saving reading locally", e)
                return@withContext Result.failure(e)
            }

            if (NetworkUtils.isNetworkAvailable(context)) {
                try {
                    val recentReadings = readingsCollection
                        .whereEqualTo("consumerAccountNumber", readingDataWithTempIdAndAddress.consumerAccountNumber)
                        .whereEqualTo("presentReading", readingDataWithTempIdAndAddress.presentReading)
                        .whereGreaterThan("readingDate", Timestamp(readingDataWithTempIdAndAddress.readingDate.toDate().time - 60_000))
                        .whereLessThanOrEqualTo("readingDate", Timestamp(readingDataWithTempIdAndAddress.readingDate.toDate().time + 300_000))
                        .limit(1)
                        .get(Source.DEFAULT)
                        .await()

                    if (!recentReadings.isEmpty) {
                        val existingFirestoreReading = recentReadings.documents.first().toObject(MeterReadingData::class.java)
                        if (existingFirestoreReading != null) {
                            Log.w("MeterReadingRepository", "Duplicate reading detected in Firestore: ${existingFirestoreReading.readingID}. Updating local to match.")
                            withContext(NonCancellable) {
                                meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, existingFirestoreReading.readingID)
                            }
                            consumerRepository.refreshConsumerAfterSync(consumerDocumentId)
                            return@withContext Result.success(existingFirestoreReading)
                        }
                    }
                    val firestoreReadingId = readingsCollection.document().id
                    val finalReadingDataForFirestore = readingDataWithTempIdAndAddress.copy(readingID = firestoreReadingId)
                    Log.d("MeterReadingRepository", "Preparing to save to Firestore: ID=$firestoreReadingId, serviceAddress=${finalReadingDataForFirestore.serviceAddress}, readByUserId=${finalReadingDataForFirestore.readByUserId}")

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
                    consumerRepository.refreshConsumerAfterSync(consumerDocumentId)
                    Log.d("MeterReadingRepository", "Reading saved to Firestore: $firestoreReadingId and local record updated.")
                    return@withContext Result.success(finalReadingDataForFirestore)

                } catch (e: Exception) {
                    Log.e("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), but Firestore sync failed during save. Will sync later.", e)
                    return@withContext Result.success(readingDataWithTempIdAndAddress)
                }
            } else {
                Log.d("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), network unavailable.")
                return@withContext Result.success(readingDataWithTempIdAndAddress)
            }
        }
    }

    suspend fun getReadingsForConsumer(consumerAccountNumber: String): Result<List<MeterReadingData>> {
        return withContext(Dispatchers.IO) {
            try {
                // Try local database first
                val localConsumerReadings = meterReadingDao.getReadingsForConsumerAccount(consumerAccountNumber)
                    .first()
                    .map { it.toMeterReadingData() }
                if (localConsumerReadings.isNotEmpty()) {
                    Log.d("MeterReadingRepository", "Fetched ${localConsumerReadings.size} readings for $consumerAccountNumber from local DB")
                    return@withContext Result.success(localConsumerReadings)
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
    }

    suspend fun getReadingById(readingID: String): Result<MeterReadingData> {
        return withContext(Dispatchers.IO) {
            try {
                // Always try local database first
                val localReadingEntity = meterReadingDao.getReadingById(readingID).firstOrNull()
                if (localReadingEntity != null) {
                    Log.d("MeterReadingRepository", "Fetched reading $readingID from local DB. Synced: ${localReadingEntity.isSynced}")
                    return@withContext Result.success(localReadingEntity.toMeterReadingData())
                }

                // If not found locally and online, try Firestore
                val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
                Log.d("MeterReadingRepository", "No local reading for $readingID, fetching from Firestore with source: $source")
                val documentSnapshot = readingsCollection.document(readingID).get(source).await()
                val firestoreReading = documentSnapshot.toObject(MeterReadingData::class.java)

                if (firestoreReading != null) {
                    val consumer = consumersCollection.document(firestoreReading.consumerAccountNumber).get(source).await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(firestoreReading.readingDate.toDate())
                        withContext(NonCancellable) {
                            meterReadingDao.insert(firestoreReading.toEntity(consumer, billingPeriod, isSyncedStatus = true, localIdToUse = firestoreReading.readingID))
                            consumerRepository.refreshConsumerAfterSync(firestoreReading.consumerAccountNumber)
                        }
                        Log.d("MeterReadingRepository", "Fetched reading $readingID from Firestore and cached locally.")
                    }
                    return@withContext Result.success(firestoreReading)
                } else {
                    Log.w("MeterReadingRepository", "No reading found for $readingID in Firestore.")
                    return@withContext Result.failure(Exception("Reading not found for $readingID"))
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error fetching reading $readingID", e)
                return@withContext Result.failure(e)
            }
        }
    }

    suspend fun getAllReadings(userAreaOffice: String? = null, pageSize: Int = 50, page: Int = 0, source: Source = Source.CACHE): Result<List<MeterReadingData>> {
        return withContext(Dispatchers.IO) {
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
            if (NetworkUtils.isNetworkAvailable(context) || source == Source.CACHE) {
                try {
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
            return@withContext if (combinedReadings.isNotEmpty() || localReadings.isNotEmpty()) {
                Result.success(combinedReadings)
            } else if (localError != null) {
                Result.failure(localError)
            } else {
                Result.success(emptyList())
            }
        }
    }

    suspend fun syncLocalReadings(areaOffice: String? = null): Result<Pair<Int, Int>> {
        return withContext(Dispatchers.IO) {
            if (!NetworkUtils.isNetworkAvailable(context)) {
                Log.i("MeterReadingRepository", "Sync attempt skipped: Network unavailable.")
                return@withContext Result.success(0 to 0)
            }
            var successfulSyncs = 0
            var failedSyncs = 0
            try {
                val unsyncedEntities = meterReadingDao.getUnsyncedReadingsList()
                    .filter { areaOffice == null || it.serviceAddress == areaOffice }
                if (unsyncedEntities.isEmpty()) {
                    Log.d("MeterReadingRepository", "No local readings to sync for area: ${areaOffice ?: "All"}")
                    return@withContext Result.success(0 to 0)
                }
                Log.d("MeterReadingRepository", "Found ${unsyncedEntities.size} unsynced readings for area: ${areaOffice ?: "All"}. Attempting sync...")
                for (localEntity in unsyncedEntities) {
                    val localTemporaryId = localEntity.readingID // This is the UUID
                    val readingDataToSync = localEntity.toMeterReadingData()
                    try {
                        val firestoreDuplicateQuery = readingsCollection
                            .whereEqualTo("consumerAccountNumber", readingDataToSync.consumerAccountNumber)
                            .whereEqualTo("presentReading", readingDataToSync.presentReading)
                            .whereEqualTo("readingDate", readingDataToSync.readingDate)
                            .limit(1)
                            .get(Source.DEFAULT)
                            .await()

                        if (!firestoreDuplicateQuery.isEmpty) {
                            val existingFirestoreDocId = firestoreDuplicateQuery.documents.first().id
                            Log.w("MeterReadingRepository", "Duplicate found in Firestore (ID: $existingFirestoreDocId) for local reading (temp ID: $localTemporaryId). Updating local status.")
                            withContext(NonCancellable) {
                                meterReadingDao.updateIdAndMarkAsSynced(localTemporaryId, existingFirestoreDocId)
                            }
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
                        consumerRepository.refreshConsumerAfterSync(finalReadingForFirestore.consumerAccountNumber)
                        successfulSyncs++
                        Log.d("MeterReadingRepository", "Synced local reading (Old temp ID: $localTemporaryId, New Firestore ID: $firestoreGeneratedId)")

                    } catch (syncSingleError: Exception) {
                        failedSyncs++
                        Log.e("MeterReadingRepository", "Error syncing reading with temp ID $localTemporaryId", syncSingleError)
                    }
                }
                Log.d("MeterReadingRepository", "Sync process finished. Successful: $successfulSyncs, Failed: $failedSyncs")
                return@withContext Result.success(successfulSyncs to failedSyncs)
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "General error during syncLocalReadings", e)
                return@withContext Result.failure(e)
            }
        }
    }

    suspend fun deleteReadingsForArea(userId: String, areaOffice: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            if (areaOffice.isBlank()) {
                Log.w("MeterReadingRepo", "Area Office is blank. Cannot delete readings.")
                return@withContext Result.failure(IllegalArgumentException("Area Office must be provided."))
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
                    val querySnapshot = readingsCollection
                        .whereEqualTo("serviceAddress", areaOffice)
                        .get(Source.DEFAULT)
                        .await()
                    if (querySnapshot.isEmpty) {
                        Log.d("MeterReadingRepo", "No Firestore readings found for Area: $areaOffice")
                    } else {
                        val batch = firestore.batch()
                        var matchingReadings = 0
                        querySnapshot.documents.forEach { document ->
                            val reading = document.toObject(MeterReadingData::class.java)
                            Log.d("MeterReadingRepo", "Firestore reading considered: ID=${reading?.readingID}, UserID=${reading?.readByUserId}, Address=${reading?.serviceAddress}")
                            if (reading != null && reading.serviceAddress == areaOffice) {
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
            return@withContext if (operationError != null) {
                Log.e("MeterReadingRepo", "Deletion failed for Area: $areaOffice. Error: ${operationError.message}")
                Result.failure(operationError)
            } else {
                Log.d("MeterReadingRepo", "Deletion completed. Local rows deleted: $lastLocalDeletedCount, Firestore rows deleted: $lastFirestoreDeletedCount for Area: $areaOffice")
                Result.success(Unit)
            }
        }
    }

    fun getDeletedCount(): Int {
        return lastLocalDeletedCount + lastFirestoreDeletedCount
    }

    suspend fun getUnsyncedReadingsList(): List<MeterReadingData> {
        return withContext(Dispatchers.IO) {
            meterReadingDao.getUnsyncedReadingsList().map { it.toMeterReadingData() }
        }
    }
}