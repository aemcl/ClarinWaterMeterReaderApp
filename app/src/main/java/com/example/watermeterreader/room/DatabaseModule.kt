package com.example.watermeterreader.room

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.example.watermeterreader.notifications.SyncNotificationDao
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideMeterReadingDatabase(@ApplicationContext appContext: Context): MeterReadingDatabase {
        return Room.databaseBuilder(
            appContext,
            MeterReadingDatabase::class.java,
            "water_meter_reader_database"
        )
            .fallbackToDestructiveMigration(false)
            .build()
    }
    @Provides
    fun provideMeterReadingDao(database: MeterReadingDatabase): MeterReadingDao {
        return database.meterReadingDao()
    }
    @Provides
    fun provideConsumerDao(database: MeterReadingDatabase): ConsumerDao {
        return database.consumerDao()
    }

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext appContext: Context): WorkManager {
        return WorkManager.getInstance(appContext)
    }

    @Provides
    @Singleton
    fun provideNotificationDao(database: MeterReadingDatabase): SyncNotificationDao {
        return database.syncNotificationDao()
    }
}