package com.example.watermeterreader.model
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class MeterReadingData(
    val consumerAccountNumber: Int,
    var presentReading: Int,
    var cubicMeterUsed: Int,
    var amount: Float,
    val timestamp: Long,

){
    constructor() : this(0, 0, 0, 0f,0)
}