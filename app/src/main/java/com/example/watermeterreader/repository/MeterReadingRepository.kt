package com.example.watermeterreader.repository

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.meterreading.toEntity
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.room.receiptnumber.ReceiptNumberCounter
import com.example.watermeterreader.room.receiptnumber.ReceiptNumberDao
import com.example.watermeterreader.utils.NetworkUtils
import com.example.watermeterreader.utils.PreferencesManager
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
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Suppress("DEPRECATION")
@Singleton
class MeterReadingRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    val meterReadingDao: MeterReadingDao,
    internal val context: Context,
    private val consumerRepository: ConsumerRepository,
    private val auth: FirebaseAuth,
    private val preferencesManager: PreferencesManager,
    private val receiptNumberDao: ReceiptNumberDao
) {
    private val readingsCollection = firestore.collection("meterReadings")
    internal val consumersCollection = firestore.collection("consumers")
    private val settingsCollection = firestore.collection("receiptNumber")

    suspend fun syncReceiptNumber(userId: String, deviceId: String) {
        withContext(Dispatchers.IO) {
            if (!NetworkUtils.isNetworkAvailable(context)) {
                Log.d("MeterReadingRepository", "No network, skipping receipt number sync for user: $userId")
                return@withContext
            }
            try {
                // Fetch local counter before transaction
                val localCounter = receiptNumberDao.getCounter("counter_$userId")
                    ?: ReceiptNumberCounter(id = "counter_$userId", lastReceiptNumber = 0)
                val localNumber = localCounter.lastReceiptNumber

                val docRef = settingsCollection.document("receipt_counter_$userId")
                firestore.runTransaction { transaction ->
                    val snapshot = transaction.get(docRef)
                    val currentServerNumber = snapshot.getLong("last_receipt_number")?.toInt() ?: 0
                    val maxNumber = maxOf(currentServerNumber, localNumber)
                    transaction.set(docRef, mapOf("last_receipt_number" to maxNumber))
                    maxNumber // Return maxNumber for use after transaction
                }.await().let { maxNumber ->
                    // Update local counter after transaction
                    receiptNumberDao.insert(ReceiptNumberCounter(id = "counter_$userId", lastReceiptNumber = maxNumber))
                }
                Log.d("MeterReadingRepository", "Receipt number synced successfully for user: $userId")
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Failed to sync receipt number for user: $userId: ${e.message}")
            }
        }
    }


    @SuppressLint("DefaultLocale")
    suspend fun generateReceiptNumber(userId: String, deviceId: String): String {
        return withContext(Dispatchers.IO) {
            val timestamp = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(Date())
            val counter = if (NetworkUtils.isNetworkAvailable(context)) {
                val docRef = settingsCollection.document("receipt_counter_$userId")
                val newNumber = firestore.runTransaction { transaction ->
                    val snapshot = transaction.get(docRef)
                    val currentNumber = snapshot.getLong("last_receipt_number")?.toInt() ?: 0
                    val newNumber = currentNumber + 1
                    transaction.set(docRef, mapOf("last_receipt_number" to newNumber))
                    newNumber
                }.await()
                receiptNumberDao.insert(ReceiptNumberCounter(id = "counter_$userId", lastReceiptNumber = newNumber))
                newNumber
            } else {
                val localCounter = receiptNumberDao.getCounter() ?: ReceiptNumberCounter(id = "counter_$userId")
                val newNumber = localCounter.lastReceiptNumber + 1
                receiptNumberDao.insert(ReceiptNumberCounter(id = "counter_$userId", lastReceiptNumber = newNumber))
                newNumber
            }
            String.format("WMR-%s-%s-%03d", timestamp, deviceId.take(8), counter)
        }
    }

    suspend fun saveReadingAndUpdateConsumer(
        meterReadingData: MeterReadingData,
        deviceId: String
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
                _barangay = meterReadingData.barangay.ifEmpty { consumer.barangay },
                readByUserId = meterReadingData.readByUserId,
                readByUserName = meterReadingData.readByUserName,
                receiptNumber = meterReadingData.receiptNumber
            )
            Log.d("MeterReadingRepository", "Saving reading with barangay: ${readingDataWithTempIdAndAddress.barangay}, readByUserId: ${readingDataWithTempIdAndAddress.readByUserId}, receiptNumber: ${readingDataWithTempIdAndAddress.receiptNumber}")

            val localReadingEntity = readingDataWithTempIdAndAddress.toEntity(
                consumer = consumer,
                billingPeriod = billingPeriod,
                isSyncedStatus = false,
                localIdToUse = localGeneratedReadingId
            )

            try {
                withContext(NonCancellable) {
                    meterReadingDao.insert(localReadingEntity)
                    Log.d("MeterReadingRepository", "Reading saved locally with temp ID: $localGeneratedReadingId, receiptNumber: ${readingDataWithTempIdAndAddress.receiptNumber}")
                }
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error saving reading locally", e)
                return@withContext Result.failure(e)
            }

            if (NetworkUtils.isNetworkAvailable(context)) {
                try {
                    // Check for duplicate receipt number in Firestore
                    val existingReading = readingsCollection
                        .whereEqualTo("receiptNumber", readingDataWithTempIdAndAddress.receiptNumber)
                        .limit(1)
                        .get(Source.DEFAULT)
                        .await()

                    var finalReadingDataForFirestore = readingDataWithTempIdAndAddress
                    if (!existingReading.isEmpty) {
                        // Conflict detected, assign new receipt number
                        val newReceiptNumber = generateReceiptNumber(meterReadingData.readByUserId, deviceId)
                        finalReadingDataForFirestore = readingDataWithTempIdAndAddress.copy(receiptNumber = newReceiptNumber)
                        Log.d("MeterReadingRepository", "Receipt number conflict detected, assigned new receipt number: $newReceiptNumber")
                    }

                    val readingMillis = finalReadingDataForFirestore.readingDate.toDate().time
                    val lowerBoundSeconds = (readingMillis - 60_000) / 1000
                    val upperBoundSeconds = (readingMillis + 300_000) / 1000
                    val lowerBoundNanos = ((readingMillis - 60_000) % 1000 * 1_000_000).toInt()
                    val upperBoundNanos = ((readingMillis + 300_000) % 1000 * 1_000_000).toInt()

                    val recentReadings = readingsCollection
                        .whereEqualTo("consumerId", finalReadingDataForFirestore.consumerId)
                        .whereEqualTo("presentReading", finalReadingDataForFirestore.presentReading)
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
                    val finalReadingData = finalReadingDataForFirestore.copy(readingID = firestoreReadingId)
                    Log.d("MeterReadingRepository", "Preparing to save to Firestore: ID=$firestoreReadingId, barangay=${finalReadingData.barangay}, readByUserId=${finalReadingData.readByUserId}, receiptNumber=${finalReadingData.receiptNumber}")

                    firestore.runTransaction { transaction ->
                        val newReadingRef = readingsCollection.document(firestoreReadingId)
                        transaction.set(newReadingRef, finalReadingData)
                        transaction.update(
                            consumersCollection.document(actualConsumerDocumentId),
                            mapOf(
                                "previousReading" to finalReadingData.previousReading,
                                "lastReadingDate" to finalReadingData.readingDate,
                                "presentReading" to finalReadingData.presentReading
                            )
                        )
                    }.await()

                    withContext(NonCancellable) {
                        meterReadingDao.updateIdAndMarkAsSynced(localGeneratedReadingId, firestoreReadingId)
                    }
                    consumerRepository.refreshConsumerAfterSync(actualConsumerDocumentId)
                    Log.d("MeterReadingRepository", "Reading saved to Firestore: $firestoreReadingId and local record updated.")
                    syncReceiptNumber(meterReadingData.readByUserId, deviceId)
                    return@withContext Result.success(finalReadingData)
                } catch (e: Exception) {
                    Log.e("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId, receiptNumber: ${readingDataWithTempIdAndAddress.receiptNumber}), but Firestore sync failed during save: ${e.message}")
                    return@withContext Result.success(readingDataWithTempIdAndAddress)
                }
            } else {
                Log.d("MeterReadingRepository", "Saved locally (ID: $localGeneratedReadingId, receiptNumber: ${readingDataWithTempIdAndAddress.receiptNumber}), network unavailable.")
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
        val deviceId = currentUser.uid.take(8)
        Log.d("MeterReadingRepository", "Authenticated user: ${currentUser.email}, uid: ${currentUser.uid}")

        for (reading in unsyncedReadings) {
            try {
                val meterReadingData = reading.toMeterReadingData()
                Log.d("MeterReadingRepository", "Syncing reading ${reading.readingID} with data: $meterReadingData")

                // Check for duplicate receipt number
                val existingReading = readingsCollection
                    .whereEqualTo("receiptNumber", meterReadingData.receiptNumber)
                    .limit(1)
                    .get(Source.DEFAULT)
                    .await()

                var finalReadingData = meterReadingData
                if (!existingReading.isEmpty) {
                    // Conflict detected, assign new receipt number
                    val newReceiptNumber = generateReceiptNumber(meterReadingData.readByUserId, deviceId)
                    finalReadingData = meterReadingData.copy(receiptNumber = newReceiptNumber)
                    Log.d("MeterReadingRepository", "Receipt number conflict detected during sync, assigned new receipt number: $newReceiptNumber")
                }

                val readingMillis = finalReadingData.readingDate.toDate().time
                val lowerBoundSeconds = (readingMillis - 60_000) / 1000
                val upperBoundSeconds = (readingMillis + 300_000) / 1000
                val lowerBoundNanos = ((readingMillis - 60_000) % 1000 * 1_000_000).toInt()
                val upperBoundNanos = ((readingMillis + 300_000) % 1000 * 1_000_000).toInt()

                val recentReadings = try {
                    readingsCollection
                        .whereEqualTo("consumerId", finalReadingData.consumerId)
                        .whereEqualTo("presentReading", finalReadingData.presentReading)
                        .whereGreaterThan("readingDate", Timestamp(lowerBoundSeconds, lowerBoundNanos))
                        .whereLessThanOrEqualTo("readingDate", Timestamp(upperBoundSeconds, upperBoundNanos))
                        .limit(1)
                        .get(Source.DEFAULT)
                        .await()
                } catch (e: Exception) {
                    Log.w("MeterReadingRepository", "Error checking for duplicates: ${e.message}")
                    continue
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

                val finalReadingDataForFirestore = finalReadingData.copy(readingID = firestoreDoc.id)

                // Fetch consumer document ID
                val consumerQuerySnapshot = consumersCollection
                    .whereEqualTo("consumerId", finalReadingData.consumerId)
                    .get(Source.DEFAULT)
                    .await()
                if (consumerQuerySnapshot.isEmpty) {
                    Log.e("MeterReadingRepository", "Consumer not found for consumerId: ${finalReadingData.consumerId}")
                    failedSyncs++
                    continue
                }
                val consumerDocumentId = consumerQuerySnapshot.documents.first().id

                // Save reading and update consumer in a transaction
                firestore.runTransaction { transaction ->
                    val newReadingRef = readingsCollection.document(firestoreDoc.id)
                    transaction.set(newReadingRef, finalReadingDataForFirestore)
                    transaction.update(
                        consumersCollection.document(consumerDocumentId),
                        mapOf(
                            "previousReading" to finalReadingDataForFirestore.previousReading,
                            "lastReadingDate" to finalReadingDataForFirestore.readingDate,
                            "presentReading" to finalReadingDataForFirestore.presentReading
                        )
                    )
                }.await()

                Log.d("MeterReadingRepository", "Successfully synced reading ${reading.readingID} to ${firestoreDoc.id}")
                withContext(NonCancellable) {
                    meterReadingDao.updateIdAndMarkAsSynced(reading.readingID, firestoreDoc.id)
                }
                successfulSyncs++

                // Refresh consumer data
                consumerRepository.refreshConsumerAfterSync(finalReadingData.consumerId)
            } catch (e: Exception) {
                Log.e("MeterReadingRepository", "Error syncing reading with temp ID ${reading.readingID}: ${e.message}", e)
                failedSyncs++
            }
        }

        Log.d("MeterReadingRepository", "Sync process finished. Successful: $successfulSyncs, Failed: $failedSyncs")
        syncReceiptNumber(currentUser.uid, deviceId)
        return Result.success(Pair(successfulSyncs, failedSyncs))
    }

    suspend fun getUnsyncedReadingsList(): List<MeterReadingData> {
        return withContext(Dispatchers.IO) {
            meterReadingDao.getUnsyncedReadingsList().map { it.toMeterReadingData() }
        }
    }
}