package com.example.watermeterreader.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface MeterReadingDAO {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(reading: LocalMeterReadingData): Long

    @Query("SELECT * FROM local_meter_readings WHERE isSynced = 0 ORDER BY readingDate DESC")
    suspend fun getUnsyncedReadings(): List<LocalMeterReadingData>

    @Update
    suspend fun updateReading(reading: LocalMeterReadingData) // Or a specific method to mark as synced

    @Query("UPDATE local_meter_readings SET isSynced = 1, readingID = :firestoreId WHERE id = :localId")
    suspend fun markReadingAsSynced(localId: Int, firestoreId: String)

    @Query("SELECT * FROM local_meter_readings ORDER BY readingDate DESC")
    suspend fun getAllLocalReadings(): List<LocalMeterReadingData>

    @Query("SELECT * FROM local_meter_readings WHERE consumerAccountNumber = :accountNumber ORDER BY readingDate DESC")
    suspend fun getLocalReadingsForConsumer(accountNumber: String): List<LocalMeterReadingData>
}