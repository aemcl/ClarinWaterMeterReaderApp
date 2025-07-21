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
    suspend fun insert(reading: MeterReadingEntity)

    @Query("SELECT * FROM meter_readings ORDER BY readingDate DESC")
    fun getAllReadings(): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE consumerAccountNumber = :accountNumber ORDER BY readingDate DESC")
    fun getReadingsForConsumerAccount(accountNumber: String): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE isSynced = 0 ORDER BY readingDate DESC")
    fun getUnsyncedReadings(): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE serviceAddress = :area ORDER BY readingDate DESC")
    fun getAllReadingsByArea(area: String): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE readingID = :readingID LIMIT 1")
    fun getReadingById(readingID: String): Flow<MeterReadingEntity?>

    @Update
    suspend fun update(reading: MeterReadingEntity)

    @Query("UPDATE meter_readings SET readingID = :firestoreId, isSynced = 1 WHERE meterSerial = :meterSerial")
    suspend fun markReadingAsSynced(meterSerial: String, firestoreId: String)

    @Query("DELETE FROM meter_readings WHERE readByUserId = :userId AND serviceAddress = :areaOffice")
    suspend fun deleteReadingsByUserIdAndArea(userId: String, areaOffice: String): Int

    @Query("DELETE FROM meter_readings")
    suspend fun deleteAllReadings()
}
