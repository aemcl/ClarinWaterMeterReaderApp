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
        Index(value = ["consumerId"], unique = true),
        Index(value = ["consumerName"]),
        Index(value = ["meterSerial"]),
        Index(value = ["barangay"])
    ]
)
data class ConsumerEntity(
    @PrimaryKey val consumerId: String,
    val consumerName: String,
    val meterSerial: String,
    val barangay: String,
    val consumerType: String,
    val presentReading: Int,
    val lastReadingDate: Long? = null,
    val meterloan: Double = 0.0,
    val otherCharges: Double = 0.0
)

fun Consumer.toEntity(): ConsumerEntity {
    return ConsumerEntity(
        consumerId = consumerId,
        consumerName = consumerName,
        meterSerial = meterSerial,
        barangay = barangay,
        consumerType = consumerType,
        presentReading = presentReading,
        lastReadingDate = lastReadingDate?.toDate()?.time,
        meterloan = meterloan,
        otherCharges = otherCharges
    )
}

fun ConsumerEntity.toConsumer(): Consumer {
    return Consumer(
        consumerId = consumerId,
        consumerName = consumerName,
        meterSerial = meterSerial,
        barangay = barangay,
        consumerType = consumerType,
        readingID = null, // Not in Firestore
        presentReading = presentReading,
        lastReadingDate = lastReadingDate?.let { Timestamp(Date(it)) },
        meterloan = meterloan,
        otherCharges = otherCharges
    )
}