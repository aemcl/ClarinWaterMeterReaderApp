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

    @Update
    suspend fun update(reading: MeterReadingEntity)

    @Query("SELECT * FROM meter_readings WHERE readingID = :readingID")
    fun getReadingById(readingID: String): Flow<MeterReadingEntity?>

    @Query("SELECT * FROM meter_readings WHERE consumerId = :consumerId LIMIT :limit OFFSET :offset")
    fun getReadingsForConsumerAccount(consumerId: String, limit: Int = 50, offset: Int = 0): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE isSynced = 0")
    fun getUnsyncedReadings(): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE isSynced = 0")
    suspend fun getUnsyncedReadingsList(): List<MeterReadingEntity>

    @Query("SELECT * FROM meter_readings WHERE LOWER(barangay) LIKE '%' || LOWER(:barangay) || '%' AND readingDate >= :minTimestamp LIMIT :limit OFFSET :offset")
    fun getAllReadingsByArea(barangay: String, limit: Int = 50, offset: Int = 0, minTimestamp: Long = 0L): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE readingDate >= :minTimestamp LIMIT :limit OFFSET :offset")
    fun getAllReadings(limit: Int = 50, offset: Int = 0, minTimestamp: Long = 0L): Flow<List<MeterReadingEntity>>

    @Query("UPDATE meter_readings SET isSynced = 1, readingID = :firestoreId WHERE meterSerial = :meterSerial")
    suspend fun markReadingAsSynced(meterSerial: String, firestoreId: String)

    @Query("DELETE FROM meter_readings WHERE LOWER(barangay) LIKE '%' || LOWER(:barangay) || '%' OR barangay = ''")
    suspend fun deleteReadingsByArea(barangay: String): Int

    @Query("UPDATE meter_readings SET readingID = :firestoreId, isSynced = 1 WHERE readingID = :localId")
    suspend fun updateIdAndMarkAsSynced(localId: String, firestoreId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(readings: List<MeterReadingEntity>)
}