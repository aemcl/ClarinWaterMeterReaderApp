package com.example.watermeterreader.room.meterreading

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
@Dao
interface MeterReadingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: MeterReadingEntity): Long

    @Update // Use @Update for modifying existing entities
    suspend fun update(reading: MeterReadingEntity)

    @Query("SELECT * FROM meter_readings WHERE readingID = :readingID")
    fun getReadingById(readingID: String): Flow<MeterReadingEntity?>

    @Query("SELECT * FROM meter_readings WHERE consumerAccountNumber = :consumerAccountNumber")
    fun getReadingsForConsumerAccount(consumerAccountNumber: String): Flow<List<MeterReadingEntity>>

    // --- NEW/MODIFIED for Sync ---
    @Query("SELECT * FROM meter_readings WHERE isSynced = 0")
    fun getUnsyncedReadings(): Flow<List<MeterReadingEntity>> // Flow for reactivity

    @Query("SELECT * FROM meter_readings WHERE isSynced = 0")
    suspend fun getUnsyncedReadingsList(): List<MeterReadingEntity>

    @Query("SELECT * FROM meter_readings WHERE LOWER(serviceAddress) LIKE '%' || LOWER(:area) || '%' OR serviceAddress = ''")
    fun getAllReadingsByArea(area: String): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings")
    fun getAllReadings(): Flow<List<MeterReadingEntity>>

    @Query("UPDATE meter_readings SET isSynced = 1, readingID = :firestoreId WHERE meterSerial = :meterSerial")
    suspend fun markReadingAsSynced(meterSerial: String, firestoreId: String)

    @Query("DELETE FROM meter_readings WHERE LOWER(serviceAddress) LIKE '%' || LOWER(:areaOffice) || '%' OR serviceAddress = ''")
    suspend fun deleteReadingsByArea(areaOffice: String): Int

    @Query("UPDATE meter_readings SET readingID = :firestoreId, isSynced = 1 WHERE readingID = :localId")
    suspend fun updateIdAndMarkAsSynced(localId: String, firestoreId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(readings: List<MeterReadingEntity>)
}