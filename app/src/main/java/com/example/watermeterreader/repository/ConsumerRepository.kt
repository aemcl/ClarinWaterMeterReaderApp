package com.example.watermeterreader.repository

import android.icu.text.ListFormatter
import android.util.Log
import androidx.room.Query
import com.example.watermeterreader.model.Consumer
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConsumerRepository @Inject constructor(
    private val db: FirebaseFirestore
){
    private val consumersCollection = db.collection("consumers")

    suspend fun searchConsumer(query: String, userAreaOffice: String): Result<Consumer> {
        if (userAreaOffice.isBlank()){
            Log.w("ConsumerRepository", "User area office is blank, cannot filter by area.")
            return Result.failure(Exception("User area office not provided for search."))
        }
        return try {
            // searching by consumer name
            Log.d("ConsumerRepository", "Searching for consumer name: '$query' in area: '$userAreaOffice'")
            val nameSnapshot = consumersCollection
                .whereEqualTo("consumerName", query)
                .whereEqualTo("serviceAddress", userAreaOffice)
//                .limit(1)
                .get()
                .await()
            if (!nameSnapshot.isEmpty) {
                val consumer = nameSnapshot.documents.first().toObject(Consumer::class.java)
                if (consumer != null) {
                    Log.d("ConsumerRepository", "Found consumer by name: ${consumer.consumerName} in area: ${consumer.serviceAddress}")
                    return Result.success(consumer)
                }
            }

            Log.d("ConsumerRepository", "No consumer found by name '$query' in area '$userAreaOffice'")

            // searching by meter serial number
            val serialNumber = query.toIntOrNull()
            if (serialNumber != null) {
                Log.d("ConsumerRepository", "Searching for meter serial: '$serialNumber' in area: '$userAreaOffice'")
                val serialSnapshot = consumersCollection
//                    .whereEqualTo("meterSerialNumber", serialNumber) //if meterSerialNumber is stored as Number
                    .whereEqualTo("meterSerialNumber", query) //if meterSerialNumber is stored as String
                    .whereEqualTo("serviceAddress", userAreaOffice)
//                    .limit(1)
                    .get()
                    .await()
                if (!serialSnapshot.isEmpty) {
                    val consumer = serialSnapshot.documents.first().toObject(Consumer::class.java)
                    if (consumer != null) {
                        Log.d("ConsumerRepository", "Found consumer by serial: ${consumer.meterSerialNumber} in area: ${consumer.serviceAddress}")
                        return Result.success(consumer)
                    }
                }
                Log.d("ConsumerRepository", "No consumer found by serial '$query' in area '$userAreaOffice'")
            }
            Result.failure(Exception("Consumer not found"))
        } catch (e: Exception) {
            Log.e("ConsumerRepository", "Error searching consumer", e)
            Result.failure(e)
        }
    }

    suspend fun getConsumerByAccountNumber(accountNumber: String): Result<Consumer> {
        return try {
            Log.d("ConsumerRepository", "Attempting to fetch consumer with account number: $accountNumber")
            // Query the consumers collection where consumerAccountNumber field matches
            val snapshot = consumersCollection
                .whereEqualTo("consumerAccountNumber", accountNumber)
                .limit(1)
                .get()
                .await()
            val consumer = snapshot.documents.firstOrNull()?.toObject(Consumer::class.java)
            if (consumer != null) {
                Result.success(consumer)
            } else {
                Result.failure(Exception("Consumer not found for account number: $accountNumber"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchConsumersByQuery(query: String, userAreaOffice: String): Result<List<Consumer>> {
        if (userAreaOffice.isBlank()) {
            Log.w("ConsumerRepository", "User area office is blank for suggestions, returning empty.")
            return Result.success(emptyList()) // Or Result.failure, depending on desired behavior
        }
        return try {
            // Query for consumers where consumerName contains the query AND serviceAddress matches
            val nameQuery = db.collection("consumers")
                .whereEqualTo("serviceAddress", userAreaOffice) // Filter by area
                .orderBy("consumerName") // Firestore requires orderBy for range filters on a different field
                .startAt(query)
                .endAt(query + "\uf8ff")
                .limit(5)
                .get()
                .await()

            // Query for consumers where meterSerialNumber contains the query ListFormatter.Type.AND serviceAddress matches
            val serialQuery = db.collection("consumers")
                .whereEqualTo("serviceAddress", userAreaOffice) // Filter by area
                .orderBy("meterSerialNumber") // Firestore requires orderBy for range filters on a different field
                .startAt(query)
                .endAt(query + "\uf8ff")
                .limit(5)
                .get()
                .await()

            // Combine results and remove duplicates
            val consumers = (nameQuery.documents + serialQuery.documents)
                .distinctBy { it.id }
                .mapNotNull { it.toObject(Consumer::class.java) }
            Log.d("ConsumerRepository", "Found ${consumers.size} suggestions for query '$query' in area '$userAreaOffice'")
            Result.success(consumers)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
