package com.example.watermeterreader.model
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@IgnoreExtraProperties
data class Consumer(
    @PropertyName("consumerId")
    val consumerId: String = "",

    @PropertyName("meterSerial")
    val meterSerial: String = "",

    @PropertyName("consumerName")
    val consumerName: String = "",

    @PropertyName("barangay")
    val barangay: String = "",

    @PropertyName("consumerType")
    val consumerType: String = "",

    @PropertyName("readingID")
    val readingID: String? = null,

    @PropertyName("otherCharges")
    val otherCharges: Double = 0.0,

    @PropertyName("meterloan")
    val meterloan: Double = 0.0,

    @PropertyName("presentReading")
    var presentReading: Int = 0,

    @PropertyName("lastRecordedReading")
    val lastRecordedReading: Int? = null,

    @PropertyName("lastReadingDate")
    var lastReadingDate: Timestamp? = null
) {
    constructor() : this("", "", "", "", "", null, 0.0, 0.0, 0, null)
}