package com.example.watermeterreader.room

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.notifications.SyncNotificationDao
import com.example.watermeterreader.notifications.SyncNotificationEntity
import com.example.watermeterreader.utils.MeterReading
import com.google.firebase.Timestamp
import androidx.room.Index
import kotlinx.coroutines.flow.Flow
import java.util.Date

@Entity(
    tableName = "meter_readings",
    indices = [
        Index(value = ["consumerAccountNumber"]),
        Index(value = ["serviceAddress"]),
        Index(value = ["readingDate"])
    ]
)
data class MeterReadingEntity(
    @PrimaryKey val meterSerial: String,
    val consumerAccountNumber: String,
    val presentReading: Double,
    val previousReading: Double,
    val cubicMeterUsed: Double,
    val amount: Double,
    val meterLoan: Double,
    val otherCharges: Double,
    val consumerName: String,
    val serviceAddress: String,
    val billingPeriod: String,
    val isSynced: Boolean = false,
    val readingID: String = "", // Firestore document ID
    val readByUserId: String = "",
    val readingDate: Long = System.currentTimeMillis(),
    val ratePerCubicMeter: Double
)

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

    @Update
    suspend fun update(reading: MeterReadingEntity)

    @Query("UPDATE meter_readings SET isSynced = 1, readingID = :firestoreId WHERE meterSerial = :meterSerial")
    suspend fun markReadingAsSynced(meterSerial: String, firestoreId: String)

    @Query("DELETE FROM meter_readings WHERE readByUserId = :userId AND serviceAddress = :areaOffice")
    suspend fun deleteReadingsByUserIdAndArea(userId: String, areaOffice: String): Int

    @Query("DELETE FROM meter_readings")
    suspend fun deleteAllReadings()
}

@Database(
    entities = [
        MeterReadingEntity::class,
        SyncNotificationEntity::class,
        ConsumerEntity::class
    ],
    version = 9,
    exportSchema = true
)
abstract class MeterReadingDatabase : RoomDatabase() {
    abstract fun meterReadingDao(): MeterReadingDao
    abstract fun syncNotificationDao(): SyncNotificationDao
    abstract fun consumerDao(): ConsumerDao

    companion object {
        @Volatile
        private var INSTANCE: MeterReadingDatabase? = null

        fun getDatabase(context: Context): MeterReadingDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MeterReadingDatabase::class.java,
                    "water_meter_reader_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

// Conversion functions
fun MeterReadingEntity.toMeterReading(): MeterReading {
    return MeterReading(
        meterSerial = meterSerial,
        consumerAccountNumber = consumerAccountNumber,
        presentReading = presentReading,
        previousReading = previousReading,
        cubicMeterUsed = cubicMeterUsed,
        amount = amount,
        meterLoan = meterLoan,
        otherCharges = otherCharges,
        consumerName = consumerName,
        serviceAddress = serviceAddress,
        billingPeriod = billingPeriod,
        ratePerCubicMeter = ratePerCubicMeter
    )
}

fun MeterReading.toEntity(readingID: String = ""): MeterReadingEntity {
    return MeterReadingEntity(
        meterSerial = meterSerial,
        consumerAccountNumber = consumerAccountNumber,
        presentReading = presentReading,
        previousReading = previousReading,
        cubicMeterUsed = cubicMeterUsed,
        amount = amount,
        meterLoan = meterLoan,
        otherCharges = otherCharges,
        consumerName = consumerName,
        serviceAddress = serviceAddress,
        billingPeriod = billingPeriod,
        isSynced = false,
        readingID = readingID,
        readingDate = System.currentTimeMillis(),
        ratePerCubicMeter = ratePerCubicMeter
    )
}

fun MeterReadingData.toEntity(consumer: Consumer, billingPeriod: String): MeterReadingEntity {
    return MeterReadingEntity(
        meterSerial = meterSerialNumber,
        consumerAccountNumber = consumerAccountNumber,
        presentReading = presentReading.toDouble(),
        previousReading = previousReading.toDouble(),
        cubicMeterUsed = cubicMeterUsed.toDouble(),
        amount = amount,
        meterLoan = consumer.meterloan,
        otherCharges = consumer.otherCharges,
        consumerName = consumerName,
        serviceAddress = consumer.serviceAddress,
        billingPeriod = billingPeriod,
        isSynced = false,
        readingID = readingID,
        readingDate = readingDate.toDate().time,
        ratePerCubicMeter = ratePerCubicMeter.toDouble()
    )
}

fun MeterReadingEntity.toMeterReadingData(): MeterReadingData {
    return MeterReadingData(
        readingID = readingID,
        consumerName = consumerName,
        meterSerialNumber = meterSerial,
        consumerAccountNumber = consumerAccountNumber,
        previousReading = previousReading.toInt(),
        presentReading = presentReading.toInt(),
        cubicMeterUsed = cubicMeterUsed.toInt(),
        amount = amount,
        readingDate = Timestamp(Date(readingDate)),
        readByUserId = "", // Adjust if user ID is stored
        ratePerCubicMeter = ratePerCubicMeter.toDouble()
    )
}