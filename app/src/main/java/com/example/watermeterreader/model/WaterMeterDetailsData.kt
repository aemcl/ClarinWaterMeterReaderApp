package com.example.watermeterreader.model

data class WaterMeterDetailsData(
    // Billing period fields
    val billingPeriodDayFrom: Int,
    val billingPeriodMonthFrom: String,
    val billingPeriodYearFrom: Int,
    val billingPeriodDayTo: Int,
    val billingPeriodMonthTo: String,
    val billingPeriodYearTo: Int,

    val meterloan:  Float, // Meter loan fee (e.g., "₱80.00")
    val otherCharges:  Float, // Penalty charge (e.g., "₱25.00")
    val basicCharge:  Float,// Basic charge per cubic meter (e.g., "₱126.02"
    val penaltyCharge:  Float,
){
    constructor() : this(0, "", 0, 0, "", 0, 0f, 0f, 0f, 0f)
}