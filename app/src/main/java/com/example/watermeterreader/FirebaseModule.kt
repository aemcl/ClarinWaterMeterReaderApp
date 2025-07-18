@file:Suppress("DEPRECATION")

package com.example.watermeterreader

import android.content.Context
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.room.ConsumerDao
import com.example.watermeterreader.room.MeterReadingDao
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.firestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {
    @Provides
    @Singleton
    fun provideContext(@ApplicationContext context: Context): Context{
        return context
    }

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth {
        return FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore{
        val firestore = FirebaseFirestore.getInstance()
        val settings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true) // Enable offline persistence
            .build()
        firestore.firestoreSettings = settings
        return firestore
    }

    @Provides
    @Singleton
    fun provideConsumerRepository(firestore: FirebaseFirestore, context: Context, consumerDao: ConsumerDao): ConsumerRepository {
        return ConsumerRepository(firestore, context, consumerDao)
    }

    @Provides
    @Singleton
    fun provideMeterReadingRepository(
        firestore: FirebaseFirestore,
        localDao: MeterReadingDao,
        context: Context
    ): MeterReadingRepository {
        return MeterReadingRepository(firestore, localDao, context)
    }
}