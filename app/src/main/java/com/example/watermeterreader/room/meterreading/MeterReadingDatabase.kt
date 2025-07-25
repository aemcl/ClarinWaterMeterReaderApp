package com.example.watermeterreader.room.meterreading

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.watermeterreader.room.consumer.ConsumerDao
import com.example.watermeterreader.room.consumer.ConsumerEntity
import com.example.watermeterreader.room.notifications.SyncNotificationDao
import com.example.watermeterreader.room.notifications.SyncNotificationEntity

@Database(
    entities = [
        MeterReadingEntity::class,
        SyncNotificationEntity::class,
        ConsumerEntity::class
    ],
    version = 11,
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
                    .fallbackToDestructiveMigration(false)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

