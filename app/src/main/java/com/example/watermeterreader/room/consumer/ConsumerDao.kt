package com.example.watermeterreader.room.consumer

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ConsumerDao {
    @Insert(onConflict = OnConflictStrategy.Companion.REPLACE)
    suspend fun insert(consumer: ConsumerEntity)

    @Query("SELECT * FROM consumers WHERE consumerAccountNumber = :accountNumber")
    suspend fun getConsumerByAccountNumber(accountNumber: String): ConsumerEntity?

    @Query("SELECT * FROM consumers WHERE consumerName LIKE :query || '%' AND serviceAddress = :areaOffice LIMIT 5")
    suspend fun searchConsumersByName(query: String, areaOffice: String): List<ConsumerEntity>

    @Query("SELECT * FROM consumers WHERE meterSerialNumber LIKE :query || '%' AND serviceAddress = :areaOffice LIMIT 5")
    suspend fun searchConsumersBySerial(query: String, areaOffice: String): List<ConsumerEntity>

    @Query("SELECT * FROM consumers")
    suspend fun getAllConsumers(): List<ConsumerEntity>

    @Query("SELECT * FROM consumers WHERE serviceAddress = :areaOffice")
    suspend fun getConsumersByArea(areaOffice: String): List<ConsumerEntity>
}