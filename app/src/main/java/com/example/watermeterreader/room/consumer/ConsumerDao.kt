package com.example.watermeterreader.room.consumer

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ConsumerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(consumer: ConsumerEntity)

    @Query("SELECT * FROM consumers WHERE consumerId = :consumerId")
    suspend fun getConsumerByAccountNumber(consumerId: String): ConsumerEntity?

    @Query("SELECT * FROM consumers WHERE consumerName LIKE :query || '%' AND LOWER(barangay) = LOWER(:barangay) LIMIT 5")
    suspend fun searchConsumersByName(query: String, barangay: String): List<ConsumerEntity>

    @Query("SELECT * FROM consumers WHERE meterSerial LIKE :query || '%' AND LOWER(barangay) = LOWER(:barangay) LIMIT 5")
    suspend fun searchConsumersBySerial(query: String, barangay: String): List<ConsumerEntity>

    @Query("SELECT * FROM consumers")
    suspend fun getAllConsumers(): List<ConsumerEntity>

    @Query("SELECT * FROM consumers WHERE LOWER(barangay) = LOWER(:barangay)")
    suspend fun getConsumersByArea(barangay: String): List<ConsumerEntity>

    @Query("DELETE FROM consumers")
    suspend fun clearAll() // Added to clear local cache for debugging
}