package com.example.watermeterreader.repository

import android.util.Log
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

    suspend fun searchConsumer(query: String): Result<Consumer> {
        return try {
            // searching by consumer name
            val nameSnapshot = consumersCollection
                .whereEqualTo("consumerName", query)
                .get()
                .await()
            if (!nameSnapshot.isEmpty) {
                val consumer = nameSnapshot.documents.first().toObject(Consumer::class.java)
                return Result.success(consumer!!)
            }

            // searching by meter serial number
            val serialNumber = query.toIntOrNull()
            if (serialNumber != null) {
                val serialSnapshot = consumersCollection
                    .whereEqualTo("meterSerialNumber", serialNumber)
                    .get()
                    .await()
                if (!serialSnapshot.isEmpty) {
                    val consumer = serialSnapshot.documents.first().toObject(Consumer::class.java)
                    return Result.success(consumer!!)
                }
            }
            Result.failure(Exception("Consumer not found"))
        } catch (e: Exception) {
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

    suspend fun searchConsumersByQuery(query: String): Result<List<Consumer>> {
        return try {
            // Query for consumers where consumerName or meterSerialNumber contains the query
            val nameQuery = db.collection("consumers")
                .whereGreaterThanOrEqualTo("consumerName", query)
                .whereLessThanOrEqualTo("consumerName", query + "\uf8ff")
                .limit(5) // Limit to 5 suggestions for performance
                .get()
                .await()

            val serialQuery = db.collection("consumers")
                .whereGreaterThanOrEqualTo("meterSerialNumber", query)
                .whereLessThanOrEqualTo("meterSerialNumber", query + "\uf8ff")
                .limit(5)
                .get()
                .await()

            // Combine results and remove duplicates
            val consumers = (nameQuery.documents + serialQuery.documents)
                .distinctBy { it.id }
                .mapNotNull { it.toObject(Consumer::class.java) }

            Result.success(consumers)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
