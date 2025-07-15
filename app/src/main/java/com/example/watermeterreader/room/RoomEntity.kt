package com.example.watermeterreader.room

import com.example.watermeterreader.model.MeterReadingData
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.Timestamp

@Entity(tableName = "local_meter_readings")
data class LocalMeterReadingData(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val readingID: String = "", // Firestore document ID (can be empty until synced)
    val consumerName: String,
    val meterSerialNumber: String,
    val consumerAccountNumber: String,
    val previousReading: Int,
    var presentReading: Int,
    var cubicMeterUsed: Int,
    var amount: Double,
    val readingDate: Long, // Store as Long (milliseconds) for Room, convert to Timestamp for Firebase
    val readByUserId: String = "",
    val ratePerCubicMeter: Double,
    var isSynced: Boolean = false // Crucial for tracking sync status
){
    fun toMeterReadingData(syncedReadingID: String? = null): MeterReadingData {
        return MeterReadingData(
            readingID = syncedReadingID ?: this.readingID, // Use synced ID if available
            consumerName = this.consumerName,
            meterSerialNumber = this.meterSerialNumber,
            consumerAccountNumber = this.consumerAccountNumber,
            previousReading = this.previousReading,
            presentReading = this.presentReading,
            cubicMeterUsed = this.cubicMeterUsed,
            amount = this.amount,
            readingDate = Timestamp(this.readingDate / 1000, ((this.readingDate % 1000) * 1000000).toInt()),
            readByUserId = this.readByUserId,
            ratePerCubicMeter = this.ratePerCubicMeter
        )
    }
}

// Function to convert Firestore MeterReadingData to LocalMeterReadingData
fun MeterReadingData.toLocalMeterReadingData(isSynced: Boolean): LocalMeterReadingData {
    return LocalMeterReadingData(
        readingID = this.readingID,
        consumerName = this.consumerName,
        readingDate = this.readingDate.toDate().time,
        isSynced = isSynced,
        meterSerialNumber = this.meterSerialNumber,
        consumerAccountNumber = this.consumerAccountNumber,
        previousReading = this.previousReading,
        presentReading = this.presentReading,
        cubicMeterUsed =this.cubicMeterUsed,
        amount = this.amount,
        readByUserId = this.readByUserId,
        ratePerCubicMeter = this.ratePerCubicMeter
    )
}