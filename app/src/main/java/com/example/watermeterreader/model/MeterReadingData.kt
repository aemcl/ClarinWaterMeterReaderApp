package com.example.watermeterreader.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@IgnoreExtraProperties
data class MeterReadingData(
    @PropertyName("readingID") val readingID: String = "",
    @PropertyName("consumerName") val consumerName: String = "",
    @PropertyName("meterSerial") val meterSerial: String = "",
    @PropertyName("consumerId") val consumerId: String = "",
    @PropertyName("barangay") private val _barangay: String = "",
    @PropertyName("previousReading") val previousReading: Int = 0,
    @PropertyName("presentReading") val presentReading: Int = 0,
    @PropertyName("cubicMeterUsed") val cubicMeterUsed: Int = 0,
    @PropertyName("amount") val amount: Double = 0.0,
    @PropertyName("readingDate") val readingDate: Timestamp = Timestamp.now(),
    @PropertyName("readByUserName") val readByUserName: String = "",
    @PropertyName("readByUserId") val readByUserId: String = "",
    @PropertyName("ratePerCubicMeter") val ratePerCubicMeter: Double = 0.0,
    @PropertyName("billingPeriod") val billingPeriod: String = "",
    @PropertyName("isSynced") val isSynced: Boolean = false,
    @PropertyName("meterLoan") val meterLoan: Double = 0.0,
    @PropertyName("otherCharges") val otherCharges: Double = 0.0,
    @PropertyName("receiptNumber") val receiptNumber: String = "",
) {
    constructor() : this("", "", "", "", "", 0, 0, 0, 0.0, Timestamp.now(), "", "", 0.0)
    val barangay: String
        get() = _barangay.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}