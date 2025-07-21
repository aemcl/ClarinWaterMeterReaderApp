package com.example.watermeterreader.repository

import android.content.Context
import android.util.Log
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.room.consumer.ConsumerDao
import com.example.watermeterreader.room.consumer.toConsumer
import com.example.watermeterreader.room.consumer.toEntity
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConsumerRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val context: Context,
    val consumerDao: ConsumerDao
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
                .firstOrNull { it.consumerName == query }
            if (localConsumerByName != null) {
                Log.d("ConsumerRepository", "Found consumer by name locally: ${localConsumerByName.consumerName}")
                return Result.success(localConsumerByName.toConsumer())
            }

            val serialNumber = query.toIntOrNull()?.toString()
            if (serialNumber != null) {
                val localConsumerBySerial = consumerDao.searchConsumersBySerial(serialNumber, userAreaOffice)
                    .firstOrNull { it.meterSerialNumber == serialNumber }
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
                    .whereEqualTo("serviceAddress", userAreaOffice)
                    .get()
                    .await()
                if (!nameSnapshot.isEmpty) {
                    val consumer = nameSnapshot.documents.first().toObject(Consumer::class.java)
                    if (consumer != null) {
                        consumerDao.insert(consumer.toEntity()) // Cache locally
                        Log.d("ConsumerRepository", "Found consumer by name: ${consumer.consumerName} in area: ${consumer.serviceAddress}")
                        return Result.success(consumer)
                    }
                }

                if (serialNumber != null) {
                    Log.d("ConsumerRepository", "Searching for meter serial: '$serialNumber' in area: '$userAreaOffice'")
                    val serialSnapshot = consumersCollection
                        .whereEqualTo("meterSerialNumber", serialNumber)
                        .whereEqualTo("serviceAddress", userAreaOffice)
                        .get()
                        .await()
                    if (!serialSnapshot.isEmpty) {
                        val consumer = serialSnapshot.documents.first().toObject(Consumer::class.java)
                        if (consumer != null) {
                            consumerDao.insert(consumer.toEntity()) // Cache locally
                            Log.d("ConsumerRepository", "Found consumer by serial: ${consumer.meterSerialNumber} in area: ${consumer.serviceAddress}")
                            return Result.success(consumer)
                        }
                    }
                }
            }

            Log.d("ConsumerRepository", "No consumer found for query '$query' in area '$userAreaOffice'")
            Result.failure(Exception("Consumer not found"))
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error searching consumer", e)
            Result.failure(e)
        }
    }

    suspend fun getConsumerByAccountNumber(accountNumber: String): Result<Consumer> {
        return try {
            // Try Firestore first if online
            if (NetworkUtils.isNetworkAvailable(context)) {
                Log.d("ConsumerRepository", "Fetching consumer $accountNumber from Firestore")
                val snapshot = consumersCollection
                    .whereEqualTo("consumerAccountNumber", accountNumber)
                    .limit(1)
                    .get()
                    .await()
                val consumer = snapshot.documents.firstOrNull()?.toObject(Consumer::class.java)
                if (consumer != null) {
                    withContext(NonCancellable) {
                        consumerDao.insert(consumer.toEntity())
                    }
                    Log.d("ConsumerRepository", "Found consumer in Firestore: ${consumer.consumerName}")
                    return Result.success(consumer)
                }
            }

            // Fallback to local database
            val localConsumer = consumerDao.getConsumerByAccountNumber(accountNumber)
            if (localConsumer != null) {
                Log.d("ConsumerRepository", "Found consumer locally for account number: $accountNumber")
                return Result.success(localConsumer.toConsumer())
            }

            Result.failure(Exception("Consumer not found for account number: $accountNumber"))
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error fetching consumer by account number", e)
            Result.failure(e)
        }
    }

    suspend fun searchConsumersByQuery(query: String, userAreaOffice: String): Result<List<Consumer>> {
        if (userAreaOffice.isBlank()) {
            Log.w("ConsumerRepository", "User area office is blank for suggestions, returning empty.")
            return Result.success(emptyList())
        }
        return try {
            // Try local database first
            val localConsumersByName = consumerDao.searchConsumersByName(query, userAreaOffice)
            val localConsumersBySerial = consumerDao.searchConsumersBySerial(query, userAreaOffice)
            val localConsumers = (localConsumersByName + localConsumersBySerial)
                .distinctBy { it.consumerAccountNumber }
                .map { it.toConsumer() }
            if (localConsumers.isNotEmpty()) {
                Log.d("ConsumerRepository", "Found ${localConsumers.size} local suggestions for query '$query' in area '$userAreaOffice'")
                return Result.success(localConsumers.take(5))
            }

            // Only attempt Firestore if online
            if (NetworkUtils.isNetworkAvailable(context)) {
                val nameQuery = db.collection("consumers")
                    .whereEqualTo("serviceAddress", userAreaOffice)
                    .orderBy("consumerName")
                    .startAt(query)
                    .endAt(query + "\uf8ff")
                    .limit(5)
                    .get()
                    .await()

                val serialQuery = db.collection("consumers")
                    .whereEqualTo("serviceAddress", userAreaOffice)
                    .orderBy("meterSerialNumber")
                    .startAt(query)
                    .endAt(query + "\uf8ff")
                    .limit(5)
                    .get()
                    .await()

                val consumers = (nameQuery.documents + serialQuery.documents)
                    .distinctBy { it.id }
                    .mapNotNull { it.toObject(Consumer::class.java) }
                consumers.forEach { consumerDao.insert(it.toEntity()) } // Cache locally
                Log.d("ConsumerRepository", "Found ${consumers.size} suggestions for query '$query' in area '$userAreaOffice'")
                Result.success(consumers)
            } else {
                Result.success(emptyList())
            }
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error fetching suggestions", e)
            Result.success(emptyList()) // Return empty list instead of failing
        }
    }
    // ConsumerRepository.kt
    suspend fun fetchAllConsumers(userAreaOffice: String? = null): Result<List<Consumer>> {
        return try {
            if (NetworkUtils.isNetworkAvailable(context)) {
                val query = if (userAreaOffice.isNullOrBlank()) {
                    consumersCollection.get()
                } else {
                    consumersCollection.whereEqualTo("serviceAddress", userAreaOffice).get()
                }
                val snapshot = query.await()
                val consumers = snapshot.toObjects(Consumer::class.java)
                consumers.forEach { consumerDao.insert(it.toEntity()) }
                Log.d("ConsumerRepository", "Fetched ${consumers.size} consumers from Firestore")
                Result.success(consumers)
            } else {
                val localConsumers = if (userAreaOffice.isNullOrBlank()) {
                    consumerDao.getAllConsumers()
                } else {
                    consumerDao.getConsumersByArea(userAreaOffice)
                }.map { it.toConsumer() }
                Log.d("ConsumerRepository", "Fetched ${localConsumers.size} consumers from local DB")
                Result.success(localConsumers)
            }
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error fetching consumers", e)
            Result.failure(e)
        }
    }
}
