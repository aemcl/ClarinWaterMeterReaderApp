package com.example.watermeterreader.model
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@IgnoreExtraProperties
data class Consumer(
    @PropertyName("consumerId") val consumerId: String = "",
    @PropertyName("meterSerial") val meterSerial: String = "",
    @PropertyName("consumerName") val consumerName: String = "",
    @PropertyName("barangay") private val _barangay: String = "",
    @PropertyName("consumerType") private val _consumerType: String = "",
    @PropertyName("readingID") val readingID: String? = null,
    @PropertyName("otherCharges") val otherCharges: Double = 0.0,
    @PropertyName("meterloan") val meterloan: Double = 0.0,
    @PropertyName("presentReading") var presentReading: Int = 0,
    @PropertyName("lastRecordedReading") val lastRecordedReading: Int? = null,
    @PropertyName("lastReadingDate") var lastReadingDate: Timestamp? = null
) {
    constructor() : this("", "", "", "", "", null, 0.0, 0.0, 0, null)
    val barangay: String
        get() = _barangay.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
   val rawBarangay: String
        get() = _barangay
    val consumerType: String
        get() = _consumerType.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    val rawConsumerType: String
        get() = _consumerType
}
