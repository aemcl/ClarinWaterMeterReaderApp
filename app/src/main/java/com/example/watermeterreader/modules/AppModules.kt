package com.example.watermeterreader.modules

import MIGRATION_1_2
import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.example.watermeterreader.ReadingEventService
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.repository.NotificationRepository
import com.example.watermeterreader.repository.UserRepository
import com.example.watermeterreader.room.consumer.ConsumerDao
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.example.watermeterreader.room.meterreading.MeterReadingDatabase
import com.example.watermeterreader.room.notifications.SyncNotificationDao
import com.example.watermeterreader.room.receiptnumber.ReceiptNumberDao
import com.example.watermeterreader.utils.PreferencesManager
import com.example.watermeterreader.viewmodel.NotificationsViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModules {
    @Provides
    @Singleton
    fun provideContext(@ApplicationContext context: Context): Context {
        return context
    }

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth {
        return FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun providePreferencesManager(@ApplicationContext context: Context): PreferencesManager {
        return PreferencesManager(context)
    }

    @Provides
    @Singleton
    fun provideMeterReadingDatabase(@ApplicationContext appContext: Context): MeterReadingDatabase {
        return Room.databaseBuilder(
            appContext,
            MeterReadingDatabase::class.java,
            "water_meter_reader_database"
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(false)
            .build()
    }

    @Provides
    @Singleton
    fun provideNotificationsViewModel(
        notificationRepository: NotificationRepository,
        userRepository: UserRepository
    ): NotificationsViewModel {
        return NotificationsViewModel(notificationRepository, userRepository)
    }

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore {
        val firestore = FirebaseFirestore.getInstance()
        val settings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
            .build()
        firestore.firestoreSettings = settings
        return firestore
    }

    @Provides
    @Singleton
    fun provideConsumerRepository(
        db: FirebaseFirestore,
        context: Context,
        consumerDao: ConsumerDao,
        userRepository: UserRepository
    ): ConsumerRepository {
        return ConsumerRepository(db, context, consumerDao, userRepository)
    }

    @Provides
    @Singleton
    fun provideMeterReadingRepository(
        firestore: FirebaseFirestore,
        localDao: MeterReadingDao,
        context: Context,
        consumerRepository: ConsumerRepository,
        auth: FirebaseAuth,
        preferencesManager: PreferencesManager,
        receiptNumberDao: ReceiptNumberDao
    ): MeterReadingRepository {
        return MeterReadingRepository(firestore, localDao, context, consumerRepository, auth, preferencesManager, receiptNumberDao)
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
    fun provideReceiptNumberDao(database: MeterReadingDatabase): ReceiptNumberDao {
        return database.receiptNumberDao()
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

    @Provides
    @Singleton
    fun provideReadingEventService(): ReadingEventService {
        return ReadingEventService()
    }

    @Provides
    @Singleton
    fun provideNotificationRepository(
        syncNotificationDao: SyncNotificationDao,
        userRepository: UserRepository,
        @ApplicationContext context: Context
    ): NotificationRepository {
        return NotificationRepository(syncNotificationDao, userRepository, context)
    }
}