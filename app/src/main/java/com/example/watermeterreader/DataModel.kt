package com.example.watermeterreader

data class MeterReading(
    //meter reading details of the consumer
    val consumerAccountNumber: Int = 0, // Unique account ID (e.g., "0054321")
    val meterSerialNumber: Int = 0, // Meter serial number (e.g., "MTR-789456")
    val consumerName: String = "", // Consumer name (e.g., "Juan Dela Cruz")
    val serviceAddress: String? = null, // Consumer address (e.g., "Poblacion Norte")
    val consumerType: String? = null, // Consumer type (e.g., "Residential")

    val meterloan: String? = null, // Meter loan fee (e.g., "₱80.00")
    val otherCharges: String? = null, // Penalty charge (e.g., "₱25.00")
    val previousReading: String = "", // Previous meter reading (e.g., "1460 cu.m")

    //ui for dashboard
    val basicCharge: String? = null ,// Basic charge per cubic meter (e.g., "₱126.02"
    val penaltyCharge: String? = null, // Penalty charge (e.g., "₱25.00")
    val billingPeriodDayFrom: String? = null, // Billing period start day
    val billingPeriodMonthYearFrom: String? = null, // Billing period start month/year
    val billingPeriodDayTo: String? = null, // Billing period end day
    val billingPeriodMonthYearTo: String? = null, // Billing period end month/year
    val totalUnread: String? = null, // Total unread meters
    val totalUnreadProgress: Float? = null, // Progress % for unread meters
    val totalRead: String? = null, // Total read meters
    val totalReadProgress: Float? = null, // Progress % for read meters
    val totalPenalty: String? = null, // Total penalties
    val totalPenaltyProgress: Float? = null, // Progress % for penalties

    //inputs for meter readers
    val presentReading: String = "", // Current meter reading (e.g., "1470 cu.m")
    val cubicmeterused: String = "", // Calculated usage (e.g., "10")
    val amount: Int = 0, // Calculated total amount (e.g., "270.25")

    //for Bill
    val timestamp: String = "", // When the reading was saved (e.g., "2025-07-02T11:33:00Z")
)

data class Profile(
    val readerAccNo: String = "",
    val readerName: String = "",
    val username: String = "",
    val areaOffice: String = "",
    val mobileNumber: String = ""
)

data class Notification(
    val notifLabel: String = "",
    val notifMessage: String = "",
    val notifTime: String = "",
    val id: String = "" // For document ID
)
