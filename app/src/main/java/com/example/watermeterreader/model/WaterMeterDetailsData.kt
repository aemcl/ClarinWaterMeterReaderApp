package com.example.watermeterreader.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@IgnoreExtraProperties
data class WaterMeterDetailsData(
    val lastRead: Timestamp,
    val dueDate: Timestamp,
    val meterloanFee: Double = 0.0,
    val penaltyCharge: Double = 0.0,
    val rateResidential: Double = 0.0,
    val rateCommercial: Double = 0.0,
    val rateIndustrial: Double = 0.0,
    val rateInstitutional: Double = 0.0,
    val penaltyResidential: Double = 0.0,
    val penaltyCommercial: Double = 0.0,
    val penaltyIndustrial: Double = 0.0,
    val penaltyInstitutional: Double = 0.0,
    val updatedAt: Timestamp? = null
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