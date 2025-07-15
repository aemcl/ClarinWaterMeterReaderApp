package com.example.watermeterreader.room

import android.content.Context
import androidx.room.Room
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
    @Singleton // Ensures only one instance of the database is created
    fun provideAppDatabase(@ApplicationContext appContext: Context): AppDatabase {
        return Room.databaseBuilder(
            appContext,
            AppDatabase::class.java,
            "water_meter_reader_database" // Name your database
        ).build()
    }

    @Provides
    // No need for @Singleton here if AppDatabase is @Singleton,
    // as Dagger will reuse the AppDatabase instance.
    fun provideMeterReadingDao(appDatabase: AppDatabase): MeterReadingDAO {
        return appDatabase.meterReadingDao()
    }
}