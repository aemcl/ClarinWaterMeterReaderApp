package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.room.consumer.ConsumerDao
import com.example.watermeterreader.room.consumer.toConsumer
import com.example.watermeterreader.room.consumer.toEntity
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConsumerRepository @Inject constructor(
    db: FirebaseFirestore,
    private val context: Context,
    val consumerDao: ConsumerDao,
    private val userRepository: UserRepository
) {
    private val consumersCollection = db.collection("consumers")

    suspend fun searchConsumer(query: String, barangay: String): Result<Consumer> {
        return withContext(Dispatchers.IO) {
            if (barangay.isBlank()) {
                Log.w("ConsumerRepository", "User barangay is blank, cannot filter by barangay.")
                return@withContext Result.failure(Exception("User barangay not provided for search."))
            }
            try {
                // Try local database first
                val localConsumerByName = consumerDao.searchConsumersByName(query, barangay)
                    .firstOrNull { it.consumerName.contains(query, ignoreCase = true) && it.barangay.equals(barangay, ignoreCase = true) }
                if (localConsumerByName != null) {
                    Log.d("ConsumerRepository", "Found consumer by name locally: ${localConsumerByName.consumerName}")
                    return@withContext Result.success(localConsumerByName.toConsumer())
                }

                val serialNumber = query.toIntOrNull()?.toString()
                if (serialNumber != null) {
                    val localConsumerBySerial = consumerDao.searchConsumersBySerial(serialNumber, barangay)
                        .firstOrNull { it.meterSerial.contains(serialNumber, ignoreCase = true) && it.barangay.equals(barangay, ignoreCase = true) }
                    if (localConsumerBySerial != null) {
                        Log.d("ConsumerRepository", "Found consumer by serial locally: ${localConsumerBySerial.meterSerial}")
                        return@withContext Result.success(localConsumerBySerial.toConsumer())
                    }
                }

                // Only attempt Firestore if online or using cache
                val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
                Log.d("ConsumerRepository", "Searching for consumer name: '$query' in barangay: '$barangay' with source: $source")
                // Use normalizedName for case-insensitive partial matching
                val nameSnapshot = consumersCollection
                    .whereEqualTo("barangay", barangay)
                    .whereGreaterThanOrEqualTo("normalizedName", query.lowercase())
                    .whereLessThanOrEqualTo("normalizedName", query.lowercase() + "\uf8ff")
                    .limit(1)
                    .get(source)
                    .await()
                if (!nameSnapshot.isEmpty) {
                    val consumer = nameSnapshot.documents.first().toObject(Consumer::class.java)
                    if (consumer != null) {
                        if (source == Source.DEFAULT) {
                            withContext(NonCancellable) {
                                consumerDao.insert(consumer.toEntity())
                                Log.d("ConsumerRepository", "Cached consumer ${consumer.consumerId} locally")
                            }
                        }
                        Log.d("ConsumerRepository", "Found consumer by name: ${consumer.consumerName} in barangay: ${consumer.barangay}")
                        return@withContext Result.success(consumer)
                    }
                }

                if (serialNumber != null) {
                    Log.d("ConsumerRepository", "Searching for meter serial: '$serialNumber' in barangay: '$barangay' with source: $source")
                    val serialSnapshot = consumersCollection
                        .whereEqualTo("meterSerial", serialNumber)
                        .whereEqualTo("barangay", barangay)
                        .limit(1)
                        .get(source)
                        .await()
                    if (!serialSnapshot.isEmpty) {
                        val consumer = serialSnapshot.documents.first().toObject(Consumer::class.java)
                        if (consumer != null) {
                            if (source == Source.DEFAULT) {
                                withContext(NonCancellable) {
                                    consumerDao.insert(consumer.toEntity())
                                    Log.d("ConsumerRepository", "Cached consumer ${consumer.consumerId} locally")
                                }
                            }
                            Log.d("ConsumerRepository", "Found consumer by serial: ${consumer.meterSerial} in barangay: ${consumer.barangay}")
                            return@withContext Result.success(consumer)
                        }
                    }
                }

                Log.d("ConsumerRepository", "No consumer found for query '$query' in barangay '$barangay'")
                Result.failure(Exception("Consumer not found"))
            } catch (e: Exception) {
                Log.e("ConsumerRepository", "Error searching consumer: ${e.message}")
                if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.e("ConsumerRepository", "Permission denied. Ensure user has Reader role and correct barangay.")
                }
                Result.failure(e)
            }
        }
    }

    suspend fun searchConsumersByQuery(query: String, userAreaOffice: String, source: Source = Source.CACHE): Result<List<Consumer>> {
        return withContext(Dispatchers.IO) {
            var localConsumers: List<Consumer> = emptyList()
            var localError: Exception? = null

            // Step 1: Fetch from Room database
            try {
                val localConsumerEntities = if (query.isBlank()) {
                    Log.d("ConsumerRepository", "Fetching all local consumers for barangay: $userAreaOffice")
                    consumerDao.getConsumersByArea(userAreaOffice)
                } else {
                    Log.d("ConsumerRepository", "Fetching local consumers for query: $query, barangay: $userAreaOffice")
                    consumerDao.searchConsumersByName(query, userAreaOffice) +
                            consumerDao.searchConsumersBySerial(query, userAreaOffice)
                }
                localConsumers = localConsumerEntities
                    .filter { it.barangay.equals(userAreaOffice, ignoreCase = true) }
                    .map { it.toConsumer() }
                Log.d("ConsumerRepository", "Found ${localConsumers.size} consumers in local DB for query: $query, barangay: $userAreaOffice")
            } catch (e: Exception) {
                Log.e("ConsumerRepository", "Error fetching consumers from local DB", e)
                localError = e
            }

            // Step 2: Fetch from Firestore if online or using cache
            var firestoreConsumers: List<Consumer> = emptyList()
            if (NetworkUtils.isNetworkAvailable(context) || source == Source.CACHE) {
                try {
                    Log.d("ConsumerRepository", "Fetching from Firestore with source: $source for query: $query, barangay: $userAreaOffice")
                    val firestoreQuery = if (query.isBlank()) {
                        consumersCollection
                            .whereEqualTo("barangay", userAreaOffice)
                            .limit(50)
                    } else {
                        consumersCollection
                            .whereEqualTo("barangay", userAreaOffice)
                            .whereGreaterThanOrEqualTo("normalizedName", query.lowercase())
                            .whereLessThanOrEqualTo("normalizedName", query.lowercase() + "\uf8ff")
                            .limit(50)
                    }
                    val querySnapshot = firestoreQuery.get(source).await()
                    Log.d("ConsumerRepository", "Raw Firestore results: ${querySnapshot.documents.size} for query: $query, barangay: $userAreaOffice")
                    firestoreConsumers = querySnapshot.toObjects(Consumer::class.java)
                        .filter { it.rawBarangay.equals(userAreaOffice, ignoreCase = true) } // Use rawBarangay
                    if (source == Source.DEFAULT) {
                        firestoreConsumers.forEach { consumer ->
                            withContext(NonCancellable) {
                                consumerDao.insert(consumer.toEntity())
                                Log.d("ConsumerRepository", "Cached consumer ${consumer.consumerId} locally")
                            }
                        }
                        Log.d("ConsumerRepository", "Cached ${firestoreConsumers.size} consumers from Firestore")
                    }
                } catch (e: Exception) {
                    Log.e("ConsumerRepository", "Error fetching consumers from Firestore with source: $source", e)
                    if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        Log.e("ConsumerRepository", "Permission denied. Ensure user has Reader role and correct barangay.")
                    }
                }
            }

            // Step 3: Combine results
            val combinedConsumers = (localConsumers + firestoreConsumers)
                .distinctBy { it.consumerId }
                .sortedBy { it.consumerName }
            Log.d("ConsumerRepository", "Found ${combinedConsumers.size} suggestions for query '$query' in barangay '$userAreaOffice'")

            return@withContext if (combinedConsumers.isNotEmpty() || localConsumers.isNotEmpty()) {
                Result.success(combinedConsumers)
            } else if (localError != null) {
                Result.failure(localError)
            } else {
                Result.success(emptyList())
            }
        }
    }

    suspend fun getConsumerByAccountNumber(consumerId: String): Result<Consumer?> {
        return withContext(Dispatchers.IO) {
            try {
                // Try local database first
                val localConsumer = consumerDao.getConsumerByAccountNumber(consumerId)
                if (localConsumer != null) {
                    Log.d("ConsumerRepository", "Fetched consumer $consumerId from local DB")
                    return@withContext Result.success(localConsumer.toConsumer())
                }

                // Fetch from Firestore
                val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
                Log.d("ConsumerRepository", "Fetching consumer $consumerId from Firestore with source: $source")
                val querySnapshot = consumersCollection
                    .whereEqualTo("consumerId", consumerId)
                    .get(source)
                    .await()
                val consumer = querySnapshot.documents.firstOrNull()?.toObject(Consumer::class.java)
                if (consumer != null) {
                    if (source == Source.DEFAULT) {
                        withContext(NonCancellable) {
                            consumerDao.insert(consumer.toEntity())
                            Log.d("ConsumerRepository", "Cached consumer $consumerId locally")
                        }
                    }
                    Log.d("ConsumerRepository", "Fetched consumer $consumerId from Firestore")
                    return@withContext Result.success(consumer)
                }
                Log.d("ConsumerRepository", "No consumer found for $consumerId")
                return@withContext Result.success(null)
            } catch (e: Exception) {
                Log.e("ConsumerRepository", "Error fetching consumer $consumerId: ${e.message}")
                if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.e("ConsumerRepository", "Permission denied. Ensure user has Reader role.")
                }
                return@withContext Result.failure(e)
            }
        }
    }

    suspend fun refreshConsumerAfterSync(consumerId: String): Result<Consumer?> {
        return withContext(Dispatchers.IO) {
            try {
                if (NetworkUtils.isNetworkAvailable(context)) {
                    Log.d("ConsumerRepository", "Refreshing consumer $consumerId from Firestore")
                    val querySnapshot = consumersCollection
                        .whereEqualTo("consumerId", consumerId)
                        .get(Source.DEFAULT)
                        .await()
                    val consumer = querySnapshot.documents.firstOrNull()?.toObject(Consumer::class.java)
                    if (consumer != null) {
                        withContext(NonCancellable) {
                            consumerDao.insert(consumer.toEntity())
                            Log.d("ConsumerRepository", "Refreshed consumer $consumerId in local DB with presentReading: ${consumer.presentReading}")
                        }
                        return@withContext Result.success(consumer)
                    }
                    Log.d("ConsumerRepository", "No consumer found for $consumerId in Firestore")
                    return@withContext Result.success(null)
                } else {
                    Log.d("ConsumerRepository", "Offline: Skipping Firestore refresh for $consumerId")
                    return@withContext Result.success(null)
                }
            } catch (e: Exception) {
                Log.e("ConsumerRepository", "Error refreshing consumer $consumerId: ${e.message}")
                if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.e("ConsumerRepository", "Permission denied. Ensure user has Reader role.")
                }
                return@withContext Result.failure(e)
            }
        }
    }
}