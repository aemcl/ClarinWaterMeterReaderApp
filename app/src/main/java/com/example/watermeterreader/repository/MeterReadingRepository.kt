package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.meterreading.MeterReadingEntity
import com.example.watermeterreader.room.meterreading.toEntity
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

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
    private val consumerRepository: ConsumerRepository,
    private val auth: FirebaseAuth
) {
    private val readingsCollection = firestore.collection("meterReadings")
    internal val consumersCollection = firestore.collection("consumers")
    private var lastLocalDeletedCount = 0
    private var lastFirestoreDeletedCount = 0

    suspend fun saveReading(reading: MeterReadingEntity): Result<String> {
        return withContext(Dispatchers.IO) {
            val localGeneratedReadingId = reading.readingID
            try {
                withContext(NonCancellable) {
                    meterReadingDao.insert(reading)
                    Log.d("MeterReadingRepository", "Reading saved locally with temp ID: $localGeneratedReadingId")
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error saving reading locally", e)
                return@withContext Result.failure(e)
            }

            if (NetworkUtils.isNetworkAvailable(context)) {
                try {
                    val meterReadingData = reading.toMeterReadingData()
                    val firestoreReadingId = readingsCollection.document().id
                    val finalReadingData = meterReadingData.copy(readingID = firestoreReadingId)
                    Log.d("MeterReadingRepository", "Preparing to save to Firestore: ID=$firestoreReadingId, barangay=${finalReadingData.barangay}, readByUserId=${finalReadingData.readByUserId}")

                    readingsCollection.document(firestoreReadingId).set(finalReadingData).await()
                    withContext(NonCancellable) {
                        meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, firestoreReadingId)
                    }
                    Log.d("MeterReadingRepository", "Reading saved to Firestore: $firestoreReadingId")
                    return@withContext Result.success(firestoreReadingId)
                } catch (e: Exception) {
                    Log.e("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), but Firestore sync failed: ${e.message}")
                    return@withContext Result.success(localGeneratedReadingId)
                }
            } else {
                Log.d("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), network unavailable")
                return@withContext Result.success(localGeneratedReadingId)
            }
        }
    }

    suspend fun saveReadingAndUpdateConsumer(
        meterReadingData: MeterReadingData,
        consumerDocumentId: String,
        newLastRecordedReadingForConsumer: Int
    ): Result<MeterReadingData> {
        return withContext(Dispatchers.IO) {
            val consumerId = meterReadingData.consumerId
            val consumerQuerySnapshot = try {
                consumersCollection
                    .whereEqualTo("consumerId", consumerId)
                    .get(Source.CACHE)
                    .await()
            } catch (e: Exception) {
                Log.w("MeterReadingRepository", "Cache miss for consumerId $consumerId: ${e.message}")
                try {
                    consumersCollection
                        .whereEqualTo("consumerId", consumerId)
                        .get(Source.SERVER)
                        .await()
                } catch (serverError: Exception) {
                    Log.e("MeterReadingRepository", "Failed to fetch consumer with consumerId $consumerId from server: ${serverError.message}")
                    return@withContext Result.failure(serverError)
                }
            }

            if (consumerQuerySnapshot.isEmpty) {
                Log.e("MeterReadingRepository", "Consumer not found for consumerId: $consumerId")
                return@withContext Result.failure(Exception("Consumer not found for consumerId $consumerId"))
            }

            val actualConsumerDocumentId = consumerQuerySnapshot.documents.first().id
            val consumer = consumerQuerySnapshot.documents.first().toObject(Consumer::class.java)
                ?: return@withContext Result.failure(Exception("Failed to parse consumer for consumerId $consumerId"))

            if (consumer.barangay.isBlank()) {
                Log.e("MeterReadingRepository", "Consumer $consumerId has empty barangay")
                return@withContext Result.failure(Exception("Consumer barangay is empty"))
            }

            val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                .format(meterReadingData.readingDate.toDate())

            val localGeneratedReadingId = UUID.randomUUID().toString()
            val readingDataWithTempIdAndAddress = meterReadingData.copy(
                readingID = localGeneratedReadingId,
                barangay = meterReadingData.barangay.ifEmpty { consumer.barangay },
                readByUserId = meterReadingData.readByUserId
            )
            Log.d("MeterReadingRepository", "Saving reading with barangay: ${readingDataWithTempIdAndAddress.barangay}, readByUserId: ${readingDataWithTempIdAndAddress.readByUserId}")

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
                    val readingMillis = readingDataWithTempIdAndAddress.readingDate.toDate().time
                    val lowerBoundSeconds = (readingMillis - 60_000) / 1000
                    val upperBoundSeconds = (readingMillis + 300_000) / 1000
                    val lowerBoundNanos = ((readingMillis - 60_000) % 1000 * 1_000_000).toInt()
                    val upperBoundNanos = ((readingMillis + 300_000) % 1000 * 1_000_000).toInt()

                    val recentReadings = readingsCollection
                        .whereEqualTo("consumerId", readingDataWithTempIdAndAddress.consumerId)
                        .whereEqualTo("presentReading", readingDataWithTempIdAndAddress.presentReading)
                        .whereGreaterThan("readingDate", Timestamp(lowerBoundSeconds, lowerBoundNanos))
                        .whereLessThanOrEqualTo("readingDate", Timestamp(upperBoundSeconds, upperBoundNanos))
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
                            consumerRepository.refreshConsumerAfterSync(actualConsumerDocumentId)
                            return@withContext Result.success(existingFirestoreReading)
                        }
                    }
                    val firestoreReadingId = readingsCollection.document().id
                    val finalReadingDataForFirestore = readingDataWithTempIdAndAddress.copy(readingID = firestoreReadingId)
                    Log.d("MeterReadingRepository", "Preparing to save to Firestore: ID=$firestoreReadingId, barangay=${finalReadingDataForFirestore.barangay}, readByUserId=${finalReadingDataForFirestore.readByUserId}")

                    firestore.runTransaction { transaction ->
                        val newReadingRef = readingsCollection.document(firestoreReadingId)
                        transaction.set(newReadingRef, finalReadingDataForFirestore)
                        transaction.update(
                            consumersCollection.document(actualConsumerDocumentId),
                            mapOf(
                                "previousReading" to finalReadingDataForFirestore.previousReading,
                                "lastReadingDate" to finalReadingDataForFirestore.readingDate,
                                "presentReading" to finalReadingDataForFirestore.presentReading
                            )
                        )
                    }.await()

                    withContext(NonCancellable) {
                        meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, firestoreReadingId)
                    }
                    consumerRepository.refreshConsumerAfterSync(actualConsumerDocumentId)
                    Log.d("MeterReadingRepository", "Reading saved to Firestore: $firestoreReadingId and local record updated.")
                    return@withContext Result.success(finalReadingDataForFirestore)
                } catch (e: Exception) {
                    Log.e("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), but Firestore sync failed during save: ${e.message}")
                    return@withContext Result.success(readingDataWithTempIdAndAddress)
                }
            } else {
                Log.d("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId), network unavailable.")
                return@withContext Result.success(readingDataWithTempIdAndAddress)
            }
        }
    }

    suspend fun getReadingsForConsumer(consumerId: String): Result<List<MeterReadingData>> {
        return withContext(Dispatchers.IO) {
            try {
                // Try local database first
                val localConsumerReadings = meterReadingDao.getReadingsForConsumerAccount(consumerId)
                    .first()
                    .map { it.toMeterReadingData() }
                if (localConsumerReadings.isNotEmpty()) {
                    Log.d("MeterReadingRepository", "Fetched ${localConsumerReadings.size} readings for $consumerId from local DB")
                    return@withContext Result.success(localConsumerReadings)
                }

                // Fetch from Firestore with appropriate source
                val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
                Log.d("MeterReadingRepository", "No local readings for $consumerId, fetching from Firestore with source: $source")
                val querySnapshot = readingsCollection
                    .whereEqualTo("consumerId", consumerId)
                    .orderBy("readingDate", Query.Direction.DESCENDING)
                    .get(source)
                    .await()
                val firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)

                // Cache Firestore results locally if online
                if (source == Source.DEFAULT) {
                    firestoreReadings.forEach { reading ->
                        val consumer = consumersCollection.document(consumerId).get(Source.DEFAULT).await()
                            .toObject(Consumer::class.java)
                        if (consumer != null) {
                            val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                                .format(reading.readingDate.toDate())
                            withContext(NonCancellable) {
                                meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
                                consumerRepository.refreshConsumerAfterSync(consumerId)
                            }
                        }
                    }
                    Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} readings for $consumerId from Firestore")
                }
                Result.success(firestoreReadings)
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error fetching readings for $consumerId", e)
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
                    val consumer = consumersCollection.document(firestoreReading.consumerId).get(source).await()
                        .toObject(Consumer::class.java)
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(firestoreReading.readingDate.toDate())
                        withContext(NonCancellable) {
                            meterReadingDao.insert(firestoreReading.toEntity(consumer, billingPeriod, isSyncedStatus = true, localIdToUse = firestoreReading.readingID))
                            consumerRepository.refreshConsumerAfterSync(firestoreReading.consumerId)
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

    suspend fun getAllReadings(
        barangay: String? = null,
        pageSize: Int = 50,
        page: Int = 0,
        minTimestamp: Long = 0L,
        source: Source = Source.CACHE
    ): Result<List<MeterReadingData>> {
        return withContext(Dispatchers.IO) {
            val isAreaSpecific = !barangay.isNullOrBlank()
            var localReadings: List<MeterReadingData> = emptyList()
            var localError: Exception? = null

            try {
                val readingsFlow = if (isAreaSpecific) {
                    Log.d("MeterReadingRepository", "Fetching local readings for area: $barangay, after timestamp: $minTimestamp")
                    meterReadingDao.getAllReadingsByArea(barangay, pageSize, page * pageSize, minTimestamp).first()
                } else {
                    Log.d("MeterReadingRepository", "Fetching all local readings, after timestamp: $minTimestamp")
                    meterReadingDao.getAllReadings(pageSize, page * pageSize, minTimestamp).first()
                }
                localReadings = readingsFlow.map { it.toMeterReadingData() }
                Log.d("MeterReadingRepository", "Fetched ${localReadings.size} readings from local DB (Area: ${barangay ?: "All"}, after timestamp: $minTimestamp)")
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error fetching readings from local DB", e)
                localError = e
            }

            var firestoreReadings: List<MeterReadingData> = emptyList()
            if (NetworkUtils.isNetworkAvailable(context) || source == Source.CACHE) {
                try {
                    val query = if (isAreaSpecific) {
                        readingsCollection
                            .whereEqualTo("barangay", barangay)
                            .whereGreaterThanOrEqualTo("readingDate", Timestamp(minTimestamp / 1000, 0))
                            .orderBy("readingDate", Query.Direction.DESCENDING)
                            .limit(pageSize.toLong())
                            .startAfter(page * pageSize)
                    } else {
                        readingsCollection
                            .whereGreaterThanOrEqualTo("readingDate", Timestamp(minTimestamp / 1000, 0))
                            .orderBy("readingDate", Query.Direction.DESCENDING)
                            .limit(pageSize.toLong())
                            .startAfter(page * pageSize)
                    }
                    val querySnapshot = query.get(source).await()
                    firestoreReadings = querySnapshot.toObjects(MeterReadingData::class.java)
                        .filter { it.barangay.isNotEmpty() }

                    if (source == Source.DEFAULT) {
                        firestoreReadings.forEach { reading ->
                            val consumer = consumersCollection.document(reading.consumerId).get(Source.DEFAULT).await()
                                .toObject(Consumer::class.java)
                            if (consumer != null) {
                                val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                                    .format(reading.readingDate.toDate())
                                withContext(NonCancellable) {
                                    meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
                                    consumerRepository.refreshConsumerAfterSync(reading.consumerId)
                                }
                            }
                        }
                        Log.d("MeterReadingRepository", "Fetched ${firestoreReadings.size} readings from Firestore (after timestamp: $minTimestamp)")
                    }
                } catch (e: Exception) {
                    Log.e("MeterReadingRepository", "Error fetching readings from Firestore", e)
                }
            }

            val combinedReadings = (localReadings + firestoreReadings)
                .distinctBy {
                    it.readingID.takeIf { id -> id.isNotEmpty() }
                        ?: "${it.consumerId}-${it.barangay}-${it.readingDate.seconds}-${it.presentReading}"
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

    suspend fun syncLocalReadings(): Result<Pair<Int, Int>> {
        val unsyncedReadings = meterReadingDao.getUnsyncedReadingsList()
        Log.d("MeterReadingRepository", "Found ${unsyncedReadings.size} unsynced readings for area: ${unsyncedReadings.firstOrNull()?.barangay ?: "unknown"}")

        var successfulSyncs = 0
        var failedSyncs = 0

        val currentUser = auth.currentUser
        if (currentUser == null) {
            Log.e("MeterReadingRepository", "No authenticated user found")
            return Result.failure(Exception("No authenticated user"))
        }
        Log.d("MeterReadingRepository", "Authenticated user: ${currentUser.email}, uid: ${currentUser.uid}")

        Log.d("MeterReadingRepository", "Firestore instance: ${firestore.app.name}, persistence enabled: ${firestore.firestoreSettings.isPersistenceEnabled}")

        for (reading in unsyncedReadings) {
            try {
                val meterReadingData = reading.toMeterReadingData()
                Log.d("MeterReadingRepository", "Syncing reading ${reading.readingID} with data: $meterReadingData")

                val readingMillis = meterReadingData.readingDate.toDate().time
                val lowerBoundSeconds = (readingMillis - 60_000) / 1000
                val upperBoundSeconds = (readingMillis + 300_000) / 1000
                val lowerBoundNanos = ((readingMillis - 60_000) % 1000 * 1_000_000).toInt()
                val upperBoundNanos = ((readingMillis + 300_000) % 1000 * 1_000_000).toInt()

                val recentReadings = try {
                    readingsCollection
                        .whereEqualTo("consumerId", meterReadingData.consumerId)
                        .whereEqualTo("presentReading", meterReadingData.presentReading)
                        .whereGreaterThan("readingDate", Timestamp(lowerBoundSeconds, lowerBoundNanos))
                        .whereLessThanOrEqualTo("readingDate", Timestamp(upperBoundSeconds, upperBoundNanos))
                        .limit(1)
                        .get(Source.DEFAULT)
                        .await()
                } catch (e: Exception) {
                    Log.w("MeterReadingRepository", "Error checking for duplicates: ${e.message}")
                    continue // Skip to next reading on failure
                }

                if (!recentReadings.isEmpty) {
                    val existingFirestoreReading = recentReadings.documents.first().toObject(MeterReadingData::class.java)
                    if (existingFirestoreReading != null) {
                        Log.w("MeterReadingRepository", "Duplicate reading detected in Firestore: ${existingFirestoreReading.readingID}. Updating local to match.")
                        withContext(NonCancellable) {
                            meterReadingDao.updateIdAndMarkAsSynced(reading.readingID, existingFirestoreReading.readingID)
                        }
                        successfulSyncs++
                        continue
                    }
                }

                val collectionPath = "meterReadings"
                val firestoreDoc = firestore.collection(collectionPath).document()
                Log.d("MeterReadingRepository", "Writing to Firestore path: $collectionPath/${firestoreDoc.id}")

                val finalReadingData = meterReadingData.copy(readingID = firestoreDoc.id)
                firestoreDoc.set(finalReadingData).await()
                Log.d("MeterReadingRepository", "Successfully synced reading ${reading.readingID} to ${firestoreDoc.id}")

                withContext(NonCancellable) {
                    meterReadingDao.updateIdAndMarkAsSynced(reading.readingID, firestoreDoc.id)
                }
                successfulSyncs++
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error syncing reading with temp ID ${reading.readingID}: ${e.message}", e)
                failedSyncs++
            }
        }

        Log.d("MeterReadingRepository", "Sync process finished. Successful: $successfulSyncs, Failed: $failedSyncs")
        return Result.success(Pair(successfulSyncs, failedSyncs))
    }

    suspend fun deleteReadingsForArea(userId: String, barangay: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            if (barangay.isBlank()) {
                Log.w("MeterReadingRepo", "Area Office is blank. Cannot delete readings.")
                return@withContext Result.failure(IllegalArgumentException("Area Office must be provided."))
            }
            Log.d("MeterReadingRepo", "Deleting readings for Area: $barangay")
            lastLocalDeletedCount = 0
            lastFirestoreDeletedCount = 0
            var operationError: Exception? = null

            // 1. Delete from Local Database (Room)
            try {
                val localReadings = meterReadingDao.getAllReadingsByArea(barangay).first()
                localReadings.forEach { reading ->
                    Log.d("MeterReadingRepo", "Local reading considered: ID=${reading.readingID}, UserID=${reading.readByUserId}, Address=${reading.barangay}")
                }
                lastLocalDeletedCount = meterReadingDao.deleteReadingsByArea(barangay)
                Log.d("MeterReadingRepo", "Deleted $lastLocalDeletedCount local readings for Area: $barangay")
            } catch (e: Exception) {
                Log.e("MeterReadingRepo", "Error deleting local readings for Area: $barangay", e)
                operationError = e
            }

            // 2. Delete from Firestore (if no prior error and online)
            if (operationError == null && NetworkUtils.isNetworkAvailable(context)) {
                try {
                    val querySnapshot = readingsCollection
                        .whereEqualTo("barangay", barangay)
                        .get(Source.DEFAULT)
                        .await()
                    if (querySnapshot.isEmpty) {
                        Log.d("MeterReadingRepo", "No Firestore readings found for Area: $barangay")
                    } else {
                        val batch = firestore.batch()
                        var matchingReadings = 0
                        querySnapshot.documents.forEach { document ->
                            val reading = document.toObject(MeterReadingData::class.java)
                            Log.d("MeterReadingRepo", "Firestore reading considered: ID=${reading?.readingID}, UserID=${reading?.readByUserId}, Address=${reading?.barangay}")
                            if (reading != null && reading.barangay == barangay) {
                                batch.delete(document.reference)
                                matchingReadings++
                            }
                        }
                        if (matchingReadings > 0) {
                            batch.commit().await()
                            lastFirestoreDeletedCount = matchingReadings
                            Log.d("MeterReadingRepo", "Deleted $lastFirestoreDeletedCount Firestore readings for Area: $barangay")
                        } else {
                            Log.d("MeterReadingRepo", "No Firestore readings matched Area: $barangay")
                        }
                    }
                } catch (e: Exception) {
                    Log.e("MeterReadingRepo", "Error deleting Firestore readings for Area: $barangay", e)
                    operationError = e
                }
            } else if (operationError == null && !NetworkUtils.isNetworkAvailable(context)) {
                Log.w("MeterReadingRepo", "Device offline. Local deletion ($lastLocalDeletedCount rows) completed, but Firestore deletion skipped for Area: $barangay")
            }

            // 3. Return Result
            return@withContext if (operationError != null) {
                Log.e("MeterReadingRepo", "Deletion failed for Area: $barangay. Error: ${operationError.message}")
                Result.failure(operationError)
            } else {
                Log.d("MeterReadingRepo", "Deletion completed. Local rows deleted: $lastLocalDeletedCount, Firestore rows deleted: $lastFirestoreDeletedCount for Area: $barangay")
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