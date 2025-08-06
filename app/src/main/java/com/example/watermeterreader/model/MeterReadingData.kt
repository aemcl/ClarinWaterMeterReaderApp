package com.example.watermeterreader.model
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class MeterReadingData(
    val readingID: String = "",
    val consumerName: String = "",
    val meterSerial: String = "",
    val consumerId: String = "",
    val barangay: String = "",
    val previousReading: Int = 0,
    val presentReading: Int = 0,
    val cubicMeterUsed: Int = 0,
    val amount: Double = 0.0,
    val readingDate: Timestamp = Timestamp.now(),
    val readByUserId: String = "",
    val ratePerCubicMeter: Double = 0.0,
    val billingPeriod: String = "",
    val isSynced: Boolean = false,
    val meterLoan: Double = 0.0,
    val otherCharges: Double = 0.0
){
    constructor() : this("", "","", "", "", 0, 0, 0, 0.0, Timestamp.now(), "", 0.0)
}