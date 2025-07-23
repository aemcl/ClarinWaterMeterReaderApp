package com.example.watermeterreader.room.meterreading

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.utils.MeterReading
import com.google.firebase.Timestamp
import java.util.Date
import java.util.UUID

@Entity(
    tableName = "meter_readings",
    indices = [
        Index(value = ["consumerAccountNumber"]),
        Index(value = ["serviceAddress"]),
        Index(value = ["readingDate"]),
        Index(value = ["isSynced"])
    ]
)
data class MeterReadingEntity(
    @PrimaryKey val readingID: String = "",
    val meterSerial: String,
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
    val readByUserId: String = "",
    val readingDate: Long = System.currentTimeMillis(),
    val ratePerCubicMeter: Double
)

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
        readingDate = System.currentTimeMillis(),
        ratePerCubicMeter = ratePerCubicMeter
    )
}

fun MeterReadingData.toEntity(consumer: Consumer, billingPeriod: String,isSyncedStatus: Boolean = false, localIdToUse: String? = null): MeterReadingEntity {
    return MeterReadingEntity(
        readingID = localIdToUse ?: this.readingID.ifEmpty { UUID.randomUUID().toString() },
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