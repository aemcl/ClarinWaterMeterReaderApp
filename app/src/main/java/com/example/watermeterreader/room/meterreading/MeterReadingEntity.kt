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
        Index(value = ["consumerId"]),
        Index(value = ["barangay"]),
        Index(value = ["readingDate"]),
        Index(value = ["isSynced"])
    ]
)

data class MeterReadingEntity(
    @PrimaryKey val readingID: String = "",
    val meterSerial: String,
    val consumerId: String,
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
    val readByUserName: String = "",
    val readByUserId: String,
    val readingDate: Long = System.currentTimeMillis(),
    val ratePerCubicMeter: Double,
    val receiptNumber: String = ""
)

fun MeterReadingEntity.toMeterReading(): MeterReading {
    return MeterReading(
        meterSerial = meterSerial,
        consumerId = this@toMeterReading.consumerId,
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
        readingID = localIdToUse ?: readingID.ifEmpty { UUID.randomUUID().toString() },
        meterSerial = meterSerial,
        consumerId = consumerId,
        presentReading = presentReading,
        previousReading = previousReading,
        cubicMeterUsed = cubicMeterUsed,
        amount = amount,
        meterLoan = consumer.meterloan,
        otherCharges = consumer.otherCharges,
        consumerName = consumerName,
        barangay = barangay,
        billingPeriod = billingPeriod,
        isSynced = false,
        readByUserName = readByUserName,
        readByUserId = readByUserId,
        readingDate = readingDate.toDate().time,
        ratePerCubicMeter = ratePerCubicMeter.toDouble(),
        receiptNumber = receiptNumber
    )
}

fun MeterReadingEntity.toMeterReadingData(): MeterReadingData {
    return MeterReadingData(
        readingID = readingID,
        consumerName = consumerName,
        meterSerial = meterSerial,
        consumerId = consumerId,
        _barangay = barangay,
        previousReading = previousReading.toInt(),
        presentReading = presentReading.toInt(),
        cubicMeterUsed = cubicMeterUsed.toInt(),
        amount = amount,
        readingDate = Timestamp(Date(readingDate)),
        readByUserName = readByUserName,
        readByUserId = readByUserId,
        ratePerCubicMeter = ratePerCubicMeter,
        receiptNumber = receiptNumber
    )
}