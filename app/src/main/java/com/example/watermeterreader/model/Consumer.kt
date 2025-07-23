package com.example.watermeterreader.model
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class Consumer(
    val consumerAccountNumber: String,
    val meterSerialNumber: String,
    val consumerName: String,
    val serviceAddress: String,
    val consumerType: String,
    val readingID: String? = null,

    val otherCharges: Double,
    val meterloan: Double,
    var lastRecordedReading: Int,
    var lastReadingDate: Timestamp? = null
){
    constructor() : this("", "", "", "", "","", 0.0, 0.0,0)
}
