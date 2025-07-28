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
//        // Check Google Play Services availability
//        val googleApiAvailability = GoogleApiAvailability.getInstance()
//        val resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this)
//        if (resultCode != ConnectionResult.SUCCESS) {
//            Log.e("WaterMeterReaderApp", "Google Play Services unavailable: $resultCode")
//            // Optionally notify user or fallback to offline mode
//            return
//        }
// Pre-cache data
        CoroutineScope(Dispatchers.IO).launch {
            // Fetch user’s area office first
            val userEmail = userRepository.getCurrentUserEmail()
            val areaOffice = if (userEmail != null) {
                userRepository.fetchUserDataByEmail(userEmail)
                    .getOrNull()?.areaOffice ?: "default_area_office"
            } else {
                "default_area_office"
            }

            // Use cache if offline, server if online
            val source = if (NetworkUtils.isNetworkAvailable(this@WaterMeterReaderApp)) Source.DEFAULT else Source.CACHE
            Log.d("WaterMeterReaderApp", "Pre-caching data with source: $source for area: $areaOffice")

            // Cache consumers
            consumerRepository.searchConsumersByQuery("", areaOffice).onSuccess { consumers ->
                if (source == Source.DEFAULT) {
                    consumers.forEach { consumerRepository.consumerDao.insert(it.toEntity()) }
                    Log.d("WaterMeterReaderApp", "Cached ${consumers.size} consumers for area: $areaOffice")
                }
            }.onFailure { e ->
                Log.e("WaterMeterReaderApp", "Error caching consumers", e)
            }

            // Cache meter readings
            meterReadingRepository.getAllReadings(areaOffice).onSuccess { readings ->
                if (source == Source.DEFAULT) {
                    readings.forEach { reading ->
                        val consumer = consumerRepository.getConsumerByAccountNumber(reading.consumerAccountNumber).getOrNull()
                        if (consumer != null) {
                            val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                                .format(reading.readingDate.toDate())
                            meterReadingRepository.meterReadingDao.insert(reading.toEntity(consumer, billingPeriod))
                        }
                    }
                    Log.d("WaterMeterReaderApp", "Cached ${readings.size} readings for area: $areaOffice")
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
                    val consumer = consumerRepository.getConsumerByAccountNumber(reading.consumerAccountNumber).getOrNull()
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
