package com.example.watermeterreader.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@IgnoreExtraProperties
data class WaterMeterDetailsData(
    val lastRead: Timestamp, // Default, adjust if sourced elsewhere
    val dueDate: Timestamp, // Default, adjust if sourced elsewhere
    val meterloanFee: Double = 0.0, // Default, not in globalSettings
    val penaltyCharge: Double = 0.0, // Default, not in globalSettings
    val rateResidential: Double = 0.0, // Maps to ratesByConsumerType.residential.waterRate
    val rateCommercial: Double = 0.0, // Maps to ratesByConsumerType.commercial.waterRate
    val rateIndustrial: Double = 0.0, // Maps to ratesByConsumerType.industrial.waterRate
    val rateInstitutional: Double = 0.0, // Maps to ratesByConsumerType.institutional.waterRate
    val penaltyResidential: Double = 0.0, // Maps to ratesByConsumerType.residential.penaltyRate
    val penaltyCommercial: Double = 0.0, // Maps to ratesByConsumerType.commercial.penaltyRate
    val penaltyIndustrial: Double = 0.0, // Maps to ratesByConsumerType.industrial.penaltyRate
    val penaltyInstitutional: Double = 0.0, // Maps to ratesByConsumerType.institutional.penaltyRate
    val updatedAt: Timestamp? = null // Maps to updatedAt
) {
    constructor() : this(Timestamp.now(), Timestamp.now(), 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, null)

    val billingPeriodDayFrom: Int
        get() = Calendar.getInstance().apply { time = lastRead.toDate() }.get(Calendar.DAY_OF_MONTH)

    val billingPeriodMonthFrom: String
        get() = SimpleDateFormat("MMMM", Locale.getDefault()).format(lastRead.toDate())

    val billingPeriodYearFrom: Int
        get() = Calendar.getInstance().apply { time = lastRead.toDate() }.get(Calendar.YEAR)

    val billingPeriodDayTo: Int
        get() = Calendar.getInstance().apply { time = dueDate.toDate() }.get(Calendar.DAY_OF_MONTH)

    val billingPeriodMonthTo: String
        get() = SimpleDateFormat("MMMM", Locale.getDefault()).format(dueDate.toDate())

    val billingPeriodYearTo: Int
        get() = Calendar.getInstance().apply { time = dueDate.toDate() }.get(Calendar.YEAR)
}