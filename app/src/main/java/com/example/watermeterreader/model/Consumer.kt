package com.example.watermeterreader.model
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class Consumer(
    //meter reading details of the consumer
    val consumerAccountNumber: Int, //get this during application for waterworks
    val meterSerialNumber: Int, // water Meter serial number
    val consumerName: String,
    val serviceAddress: String,
    val consumerType: String,
    val previousReading:  Int,
){
    constructor() : this(0, 0, "", "", "", 0)
}
