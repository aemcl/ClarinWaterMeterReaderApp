package com.example.watermeterreader.room.consumer

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.watermeterreader.model.Consumer
import com.google.firebase.Timestamp
import java.util.Date

@Entity(
    tableName = "consumers",
    indices = [
        Index(value = ["consumerAccountNumber"], unique = true),
        Index(value = ["consumerName"]),
        Index(value = ["meterSerialNumber"]),
        Index(value = ["serviceAddress"])
    ])
data class ConsumerEntity(
    @PrimaryKey val consumerAccountNumber: String,
    val consumerName: String,
    val meterSerialNumber: String,
    val serviceAddress: String,
    val consumerType: String,
    val lastRecordedReading: Int,
    val lastReadingDate: Long, // Store as timestamp
    val meterloan: Double,
    val otherCharges: Double
)

fun Consumer.toEntity(): ConsumerEntity {
    return ConsumerEntity(
        consumerAccountNumber = consumerAccountNumber,
        consumerName = consumerName,
        meterSerialNumber = meterSerialNumber,
        serviceAddress = serviceAddress,
        consumerType = consumerType,
        lastRecordedReading = lastRecordedReading,
        lastReadingDate = lastReadingDate?.toDate()?.time ?: 0L,
        meterloan = meterloan,
        otherCharges = otherCharges
    )
}

fun ConsumerEntity.toConsumer(): Consumer {
    return Consumer(
        consumerAccountNumber = consumerAccountNumber,
        consumerName = consumerName,
        meterSerialNumber = meterSerialNumber,
        serviceAddress = serviceAddress,
        consumerType = consumerType,
        lastRecordedReading = lastRecordedReading,
        lastReadingDate = Timestamp(Date(lastReadingDate)),
        meterloan = meterloan,
        otherCharges = otherCharges
    )
}