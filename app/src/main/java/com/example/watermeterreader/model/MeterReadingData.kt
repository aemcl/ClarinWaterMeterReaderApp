package com.example.watermeterreader.model
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class MeterReadingData(
    val readingID: String = "",
    val consumerName: String,
    val meterSerial: String,                           // Meter identifier
    val consumerID: String,                      // Links to the Consumer
    val barangay: String = "",
    val previousReading: Int,
    var presentReading: Int,
    var cubicMeterUsed: Int,                           // Calculated: previousReading - presentReading
    var amount: Double,                               // Calculated: cubicMeterUsed * rate
    val readingDate: Timestamp = Timestamp.now(),
    val readByUserId: String = "",
    val ratePerCubicMeter: Double
){
    constructor() : this("", "","", "", "", 0, 0, 0, 0.0, Timestamp.now(), "", 0.0)
}