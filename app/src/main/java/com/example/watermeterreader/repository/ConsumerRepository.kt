package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.room.consumer.ConsumerDao
import com.example.watermeterreader.room.consumer.toConsumer
import com.example.watermeterreader.room.consumer.toEntity
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConsumerRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val context: Context,
    val consumerDao: ConsumerDao,
    private val userRepository: UserRepository
){
    private val consumersCollection = db.collection("consumers")

    suspend fun searchConsumer(query: String, userAreaOffice: String): Result<Consumer> {
        if (userAreaOffice.isBlank()) {
            Log.w("ConsumerRepository", "User area office is blank, cannot filter by area.")
            return Result.failure(Exception("User area office not provided for search."))
        }
        return try {
            // Try local database first
            val localConsumerByName = consumerDao.searchConsumersByName(query, userAreaOffice)
                .firstOrNull { it.consumerName == query && it.serviceAddress.contains(userAreaOffice, ignoreCase = true) }
            if (localConsumerByName != null) {
                Log.d("ConsumerRepository", "Found consumer by name locally: ${localConsumerByName.consumerName}")
                return Result.success(localConsumerByName.toConsumer())
            }

            val serialNumber = query.toIntOrNull()?.toString()
            if (serialNumber != null) {
                val localConsumerBySerial = consumerDao.searchConsumersBySerial(serialNumber, userAreaOffice)
                    .firstOrNull { it.meterSerialNumber == serialNumber && it.serviceAddress.contains(userAreaOffice, ignoreCase = true) }
                if (localConsumerBySerial != null) {
                    Log.d("ConsumerRepository", "Found consumer by serial locally: ${localConsumerBySerial.meterSerialNumber}")
                    return Result.success(localConsumerBySerial.toConsumer())
                }
            }

            // Only attempt Firestore if online
            if (NetworkUtils.isNetworkAvailable(context)) {
                Log.d("ConsumerRepository", "Searching for consumer name: '$query' in area: '$userAreaOffice'")
                val nameSnapshot = consumersCollection
                    .whereEqualTo("consumerName", query)
                    .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                    .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                    .get(Source.DEFAULT)
                    .await()
                if (!nameSnapshot.isEmpty) {
                    val consumer = nameSnapshot.documents.first().toObject(Consumer::class.java)
                    if (consumer != null) {
                        withContext(NonCancellable) {
                            consumerDao.insert(consumer.toEntity()) // Cache locally
                        }
                        Log.d("ConsumerRepository", "Found consumer by name: ${consumer.consumerName} in area: ${consumer.serviceAddress}")
                        return Result.success(consumer)
                    }
                }

                if (serialNumber != null) {
                    Log.d("ConsumerRepository", "Searching for meter serial: '$serialNumber' in area: '$userAreaOffice'")
                    val serialSnapshot = consumersCollection
                        .whereEqualTo("meterSerialNumber", serialNumber)
                        .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                        .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                        .get(Source.DEFAULT)
                        .await()
                    if (!serialSnapshot.isEmpty) {
                        val consumer = serialSnapshot.documents.first().toObject(Consumer::class.java)
                        if (consumer != null) {
                            withContext(NonCancellable) {
                                consumerDao.insert(consumer.toEntity()) // Cache locally
                            }
                            Log.d("ConsumerRepository", "Found consumer by serial: ${consumer.meterSerialNumber} in area: ${consumer.serviceAddress}")
                            return Result.success(consumer)
                        }
                    }
                }
            } else {
                // Try Firestore cache offline
                try {
                    Log.d("ConsumerRepository", "Offline: Trying Firestore cache for query: '$query' in area: '$userAreaOffice'")
                    val nameSnapshot = consumersCollection
                        .whereEqualTo("consumerName", query)
                        .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                        .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                        .get(Source.CACHE)
                        .await()
                    if (!nameSnapshot.isEmpty) {
                        val consumer = nameSnapshot.documents.first().toObject(Consumer::class.java)
                        if (consumer != null) {
                            Log.d("ConsumerRepository", "Found consumer by name in Firestore cache: ${consumer.consumerName}")
                            return Result.success(consumer)
                        }
                    }

                    if (serialNumber != null) {
                        val serialSnapshot = consumersCollection
                            .whereEqualTo("meterSerialNumber", serialNumber)
                            .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                            .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                            .get(Source.CACHE)
                            .await()
                        if (!serialSnapshot.isEmpty) {
                            val consumer = serialSnapshot.documents.first().toObject(Consumer::class.java)
                            if (consumer != null) {
                                Log.d("ConsumerRepository", "Found consumer by serial in Firestore cache: ${consumer.meterSerialNumber}")
                                return Result.success(consumer)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("ConsumerRepository", "Error accessing Firestore cache", e)
                }
            }

            Log.d("ConsumerRepository", "No consumer found for query '$query' in area '$userAreaOffice'")
            Result.failure(Exception("Consumer not found"))
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error searching consumer", e)
            Result.failure(e)
        }
    }

    suspend fun searchConsumersByQuery(query: String, userAreaOffice: String): Result<List<Consumer>> {
        var localConsumers: List<Consumer> = emptyList()
        var localError: Exception? = null

        // Step 1: Fetch from Room database
        try {
            val localConsumerEntities = if (query.isBlank()) {
                Log.d("ConsumerRepository", "Fetching all local consumers for area: $userAreaOffice")
                consumerDao.getConsumersByArea(userAreaOffice)
            } else {
                Log.d("ConsumerRepository", "Fetching local consumers for query: $query, area: $userAreaOffice")
                consumerDao.searchConsumersByName(query, userAreaOffice) +
                        consumerDao.searchConsumersBySerial(query, userAreaOffice)
            }
            localConsumers = localConsumerEntities
                .filter { it.serviceAddress.contains(userAreaOffice, ignoreCase = true) }
                .map { it.toConsumer() }
            Log.d("ConsumerRepository", "Found ${localConsumers.size} consumers in local DB for query: $query, area: $userAreaOffice")
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error fetching consumers from local DB", e)
            localError = e
        }

        // Step 2: Fetch from Firestore if online
        var firestoreConsumers: List<Consumer> = emptyList()
        if (NetworkUtils.isNetworkAvailable(context)) {
            try {
                val source = Source.DEFAULT
                Log.d("ConsumerRepository", "Fetching from Firestore with source: $source for query: $query, area: $userAreaOffice")
                val firestoreQuery = if (query.isBlank()) {
                    consumersCollection
                        .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                        .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                        .limit(50)
                } else {
                    consumersCollection
                        .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                        .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                        .whereGreaterThanOrEqualTo("consumerName", query)
                        .whereLessThanOrEqualTo("consumerName", query + "\uf8ff")
                        .limit(50)
                }
                val querySnapshot = firestoreQuery.get(source).await()
                firestoreConsumers = querySnapshot.toObjects(Consumer::class.java)
                    .filter { it.serviceAddress.contains(userAreaOffice, ignoreCase = true) }

                // Cache Firestore results in Room
                firestoreConsumers.forEach { consumer ->
                    withContext(NonCancellable) {
                        consumerDao.insert(consumer.toEntity())
                    }
                }
                Log.d("ConsumerRepository", "Cached ${firestoreConsumers.size} consumers from Firestore")
            } catch (e: Exception) {
                Log.e("ConsumerRepository", "Error fetching consumers from Firestore", e)
            }
        } else {
            // Try Firestore cache offline
            try {
                val source = Source.CACHE
                Log.d("ConsumerRepository", "Offline: Fetching from Firestore cache for query: $query, area: $userAreaOffice")
                val firestoreQuery = if (query.isBlank()) {
                    consumersCollection
                        .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                        .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                        .limit(50)
                } else {
                    consumersCollection
                        .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                        .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                        .whereGreaterThanOrEqualTo("consumerName", query)
                        .whereLessThanOrEqualTo("consumerName", query + "\uf8ff")
                        .limit(50)
                }
                val querySnapshot = firestoreQuery.get(source).await()
                firestoreConsumers = querySnapshot.toObjects(Consumer::class.java)
                    .filter { it.serviceAddress.contains(userAreaOffice, ignoreCase = true) }
                Log.d("ConsumerRepository", "Found ${firestoreConsumers.size} consumers in Firestore cache")
            } catch (e: Exception) {
                Log.e("ConsumerRepository", "Error fetching consumers from Firestore cache", e)
            }
        }

        // Step 3: Combine results
        val combinedConsumers = (localConsumers + firestoreConsumers)
            .distinctBy { it.consumerAccountNumber }
            .sortedBy { it.consumerName }
        Log.d("ConsumerRepository", "Found ${combinedConsumers.size} suggestions for query '$query' in area '$userAreaOffice'")

        return if (combinedConsumers.isNotEmpty() || localConsumers.isNotEmpty()) {
            Result.success(combinedConsumers)
        } else if (localError != null) {
            Result.failure(localError)
        } else {
            Result.success(emptyList())
        }
    }

    suspend fun getConsumerByAccountNumber(accountNumber: String): Result<Consumer?> {
        try {
            // Try local database first
            val localConsumer = consumerDao.getConsumerByAccountNumber(accountNumber)
            if (localConsumer != null) {
                Log.d("ConsumerRepository", "Fetched consumer $accountNumber from local DB")
                return Result.success(localConsumer.toConsumer())
            }

            // Fetch from Firestore
            val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
            Log.d("ConsumerRepository", "Fetching consumer $accountNumber from Firestore with source: $source")
            val documentSnapshot = consumersCollection.document(accountNumber).get(source).await()
            val consumer = documentSnapshot.toObject(Consumer::class.java)
            if (consumer != null) {
                if (source == Source.DEFAULT) {
                    withContext(NonCancellable) {
                        consumerDao.insert(consumer.toEntity())
                    }
                }
                Log.d("ConsumerRepository", "Fetched consumer $accountNumber from Firestore")
                return Result.success(consumer)
            }
            Log.d("ConsumerRepository", "No consumer found for $accountNumber")
            return Result.success(null)
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error fetching consumer $accountNumber", e)
            return Result.failure(e)
        }
    }

    suspend fun fetchAllConsumers(userAreaOffice: String? = null): Result<List<Consumer>> {
        return try {
            if (NetworkUtils.isNetworkAvailable(context)) {
                val query = if (userAreaOffice.isNullOrBlank()) {
                    consumersCollection.get()
                } else {
                    consumersCollection
                        .whereGreaterThanOrEqualTo("serviceAddress", userAreaOffice)
                        .whereLessThanOrEqualTo("serviceAddress", userAreaOffice + "\uf8ff")
                        .get()
                }
                val snapshot = query.await()
                val consumers = snapshot.toObjects(Consumer::class.java)
                consumers.forEach {
                    withContext(NonCancellable) {
                        consumerDao.insert(it.toEntity())
                    }
                }
                Log.d("ConsumerRepository", "Fetched ${consumers.size} consumers from Firestore")
                return Result.success(consumers)
            } else {
                val localConsumers = if (userAreaOffice.isNullOrBlank()) {
                    consumerDao.getAllConsumers()
                } else {
                    consumerDao.getConsumersByArea(userAreaOffice)
                }.map { it.toConsumer() }
                Log.d("ConsumerRepository", "Fetched ${localConsumers.size} consumers from local DB")
                return Result.success(localConsumers)
            }
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error fetching consumers", e)
            return Result.failure(e)
        }
    }

    // New method to refresh consumer data after sync
    suspend fun refreshConsumerAfterSync(accountNumber: String): Result<Consumer?> {
        try {
            if (NetworkUtils.isNetworkAvailable(context)) {
                Log.d("ConsumerRepository", "Refreshing consumer $accountNumber from Firestore")
                val documentSnapshot = consumersCollection.document(accountNumber).get(Source.DEFAULT).await()
                val consumer = documentSnapshot.toObject(Consumer::class.java)
                if (consumer != null) {
                    withContext(NonCancellable) {
                        consumerDao.insert(consumer.toEntity()) // Update local Room database
                    }
                    Log.d("ConsumerRepository", "Refreshed consumer $accountNumber in local DB with lastRecordedReading: ${consumer.lastRecordedReading}")
                    return Result.success(consumer)
                }
                Log.d("ConsumerRepository", "No consumer found for $accountNumber in Firestore")
                return Result.success(null)
            } else {
                // Offline: Return local consumer if available
                val localConsumer = consumerDao.getConsumerByAccountNumber(accountNumber)
                if (localConsumer != null) {
                    Log.d("ConsumerRepository", "Offline: Returning local consumer $accountNumber")
                    return Result.success(localConsumer.toConsumer())
                }
                Log.d("ConsumerRepository", "Offline: No local consumer found for $accountNumber")
                return Result.success(null)
            }
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error refreshing consumer $accountNumber", e)
            return Result.failure(e)
        }
    }
}
