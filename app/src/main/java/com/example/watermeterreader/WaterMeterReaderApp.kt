package com.example.watermeterreader

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.room.consumer.toEntity
import com.example.watermeterreader.room.meterreading.toEntity
import com.example.watermeterreader.utils.NetworkUtils
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject


@HiltAndroidApp
class WaterMeterReaderApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var meterReadingRepository: MeterReadingRepository

    @Inject
    lateinit var consumerRepository: ConsumerRepository

    override fun onCreate() {
        super.onCreate()
        // Pre-fetch data when online
        CoroutineScope(Dispatchers.IO).launch {
            if (NetworkUtils.isNetworkAvailable(this@WaterMeterReaderApp)) {
                // Fetch and cache all consumers
                consumerRepository.searchConsumersByQuery("", "default_area_office").onSuccess { consumers ->
                    consumers.forEach { consumerRepository.consumerDao.insert(it.toEntity()) }
                }
                // Fetch and cache all readings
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
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}