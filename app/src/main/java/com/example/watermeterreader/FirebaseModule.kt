package com.example.watermeterreader

import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.room.MeterReadingDAO
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)

object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth {
        return FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore{
        return Firebase.firestore
    }

    @Provides
    @Singleton
    fun provideConsumerRepository(firestore: FirebaseFirestore): ConsumerRepository {
        return ConsumerRepository(firestore)
    }

    @Provides
    @Singleton
    fun provideMeterReadingRepository(
        firestore: FirebaseFirestore,
        localDao: MeterReadingDAO // Add the localDao parameter here
    ): MeterReadingRepository {
        // Now pass localDao to the MeterReadingRepository constructor
        return MeterReadingRepository(firestore, localDao)
    }
}