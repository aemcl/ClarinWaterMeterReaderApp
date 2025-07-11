package com.example.watermeterreader.model

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class WaterMeterDetailsData(
    // Billing period fields
    val billingPeriodFrom: Timestamp = Timestamp.now(),
    val billingPeriodTo: Timestamp = Timestamp.now(),

    val meterloanFee:  Double,
    val penaltyCharge:  Double,

    val rateResidential:  Double,
    val rateCommercial:  Double,
    val rateIndustrial:  Double,
    val rateInstitutional:  Double,
    val basicCharge:  Double,
){
    constructor() : this(Timestamp.now(),Timestamp.now(),0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)

    // Computed properties for UI display
    val billingPeriodDayFrom: Int
        get() = Calendar.getInstance().apply { time = billingPeriodFrom.toDate() }.get(Calendar.DAY_OF_MONTH)

    val billingPeriodMonthFrom: String
        get() = SimpleDateFormat("MMMM", Locale.getDefault()).format(billingPeriodFrom.toDate())

    val billingPeriodYearFrom: Int
        get() = Calendar.getInstance().apply { time = billingPeriodFrom.toDate() }.get(Calendar.YEAR)

    val billingPeriodDayTo: Int
        get() = Calendar.getInstance().apply { time = billingPeriodTo.toDate() }.get(Calendar.DAY_OF_MONTH)

    val billingPeriodMonthTo: String
        get() = SimpleDateFormat("MMMM", Locale.getDefault()).format(billingPeriodTo.toDate())

    val billingPeriodYearTo: Int
        get() = Calendar.getInstance().apply { time = billingPeriodTo.toDate() }.get(Calendar.YEAR)
}