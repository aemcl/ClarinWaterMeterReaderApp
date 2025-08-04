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
        Index(value = ["consumerID"]),
        Index(value = ["barangay"]),
        Index(value = ["readingDate"]),
        Index(value = ["isSynced"])
    ]
)

data class MeterReadingEntity(
    @PrimaryKey val readingID: String = "",
    val meterSerial: String,
    val consumerID: String,
    val presentReading: Int,
    val previousReading: Int,
    val cubicMeterUsed: Int,
    val amount: Double,
    val meterLoan: Double,
    val otherCharges: Double,
    val consumerName: String,
    val barangay: String,
    val billingPeriod: String,
    val isSynced: Boolean = false,
    val readByUserId: String,
    val readingDate: Long = System.currentTimeMillis(),
    val ratePerCubicMeter: Double
)

fun MeterReadingEntity.toMeterReading(): MeterReading {
    return MeterReading(
        meterSerial = meterSerial,
        consumerID = consumerID,
        presentReading = presentReading,
        previousReading = previousReading,
        cubicMeterUsed = cubicMeterUsed,
        amount = amount,
        meterLoan = meterLoan,
        otherCharges = otherCharges,
        consumerName = consumerName,
        barangay = barangay,
        billingPeriod = billingPeriod,
        ratePerCubicMeter = ratePerCubicMeter
    )
}

fun MeterReadingData.toEntity(consumer: Consumer, billingPeriod: String,isSyncedStatus: Boolean = false, localIdToUse: String? = null): MeterReadingEntity {
    return MeterReadingEntity(
        readingID = localIdToUse ?: this.readingID.ifEmpty { UUID.randomUUID().toString() },
        meterSerial = this@toEntity.meterSerial,
        consumerID = consumerID,
        presentReading = presentReading,
        previousReading = previousReading,
        cubicMeterUsed = cubicMeterUsed,
        amount = amount,
        meterLoan = consumer.meterloan,
        otherCharges = consumer.otherCharges,
        consumerName = consumerName,
        barangay = this.barangay,
        billingPeriod = billingPeriod,
        isSynced = false,
        readByUserId = readByUserId,
        readingDate = readingDate.toDate().time,
        ratePerCubicMeter = ratePerCubicMeter.toDouble()
    )
}

fun MeterReadingEntity.toMeterReadingData(): MeterReadingData {
    return MeterReadingData(
        readingID = readingID,
        consumerName = consumerName,
        meterSerial = meterSerial,
        consumerID = consumerID,
        barangay = barangay,
        previousReading = previousReading.toInt(),
        presentReading = presentReading.toInt(),
        cubicMeterUsed = cubicMeterUsed.toInt(),
        amount = amount,
        readingDate = Timestamp(Date(readingDate)),
        readByUserId = readByUserId, // Use entity readByUserId
        ratePerCubicMeter = ratePerCubicMeter
    )
}