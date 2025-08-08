package com.example.watermeterreader

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.repository.UserRepository
import com.example.watermeterreader.room.consumer.toEntity
import com.example.watermeterreader.room.meterreading.toEntity
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.firestore.Source
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

@Suppress("DEPRECATION")
@HiltAndroidApp
class WaterMeterReaderApp : Application(), Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory
    @Inject
    lateinit var meterReadingRepository: MeterReadingRepository
    @Inject
    lateinit var consumerRepository: ConsumerRepository
    @Inject
    lateinit var userRepository: UserRepository

    override fun onCreate() {
        super.onCreate()
        val remoteConfig = FirebaseRemoteConfig.getInstance()
        remoteConfig.setConfigSettingsAsync(
            FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(0) // Fetch every hour
                .build()
        )
        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                Log.d("WaterMeterReaderApp", "Remote Config fetched and activated successfully")
            } else {
                Log.e("WaterMeterReaderApp", "Failed to fetch Remote Config", task.exception)
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            Log.d("WaterMeterReaderApp", "Cleared local consumer cache")
            // Fetch user’s area office first
            val userEmail = userRepository.getCurrentUserEmail()
            val barangay = if (userEmail != null) {
                userRepository.fetchUserDataByEmail(userEmail)
                    .getOrNull()?.barangay ?: "default_area_office"
            } else {
                "default_area_office"
            }
            //checks internet connection and caches data
            val source = if (NetworkUtils.isNetworkAvailable(this@WaterMeterReaderApp)) Source.DEFAULT else Source.CACHE
            Log.d("WaterMeterReaderApp", "Pre-caching data with source: $source for area: $barangay")

            consumerRepository.searchConsumersByQuery("", barangay).onSuccess { consumers ->
                if (source == Source.DEFAULT) {
                    consumers.forEach { consumerRepository.consumerDao.insert(it.toEntity()) }
                    Log.d("WaterMeterReaderApp", "Cached ${consumers.size} consumers for area: $barangay")
                }
            }.onFailure { e ->
                Log.e("WaterMeterReaderApp", "Error caching consumers", e)
            }

            meterReadingRepository.getAllReadings(barangay).onSuccess { readings ->
                if (source == Source.DEFAULT) {
                    readings.forEach { reading ->
                        val consumer = consumerRepository.getConsumerByAccountNumber(reading.consumerId).getOrNull()
                        if (consumer != null) {
                            val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                                .format(reading.readingDate.toDate())
                            meterReadingRepository.meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
                        }
                    }
                    Log.d("WaterMeterReaderApp", "Cached ${readings.size} readings for area: $barangay")
                }
            }.onFailure { e ->
                Log.e("WaterMeterReaderApp", "Error caching readings", e)
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
@HiltWorker
class InitialSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val meterReadingRepository: MeterReadingRepository,
    private val consumerRepository: ConsumerRepository
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        return try {
            consumerRepository.searchConsumersByQuery("", "default_area_office").onSuccess { consumers ->
                consumers.forEach { consumerRepository.consumerDao.insert(it.toEntity()) }
            }
            meterReadingRepository.getAllReadings().onSuccess { readings ->
                readings.forEach { reading ->
                    val consumer = consumerRepository.getConsumerByAccountNumber(reading.consumerId).getOrNull()
                    if (consumer != null) {
                        val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                            .format(reading.readingDate.toDate())
                        meterReadingRepository.meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
                    }
                }
            }
            Log.i("InitialSyncWorker", "Initial sync completed successfully")
            Result.success()
        } catch (e: Exception) {
            Log.e("InitialSyncWorker", "Error during initial sync", e)
            Result.retry()
        }
    }
}
