package com.example.watermeterreader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class MeterReadingViewModel : ViewModel() {
    var consumer by mutableStateOf("Angela Evian Mae")
    var showDetails by mutableStateOf(false)
    var meterReading by mutableStateOf("")
    var meterSerial by mutableStateOf("MTR-789456")
    var accountNumber by mutableStateOf("0054321")
    var consumerName by mutableStateOf("Juan Dela Cruz")
    var serviceAddress by mutableStateOf("Poblacion Norte")
    var consumerType by mutableStateOf("Residential")
    var previousReading by mutableStateOf("1460 cu.m")
    val digitStates = List(7) { mutableStateOf("") }
    var isChecked by mutableStateOf(false)

    var meterloan by mutableStateOf("₱80.00")
    var othercharges by mutableStateOf("₱30.00 cu.m")
    var presentReading by mutableStateOf("1460 cu.m")
    var cubicmeterused by mutableStateOf("10")
    var amount by  mutableStateOf("270.25")

    //dashboard things
    var billingPeriodDayFrom by mutableStateOf("23")
    var billingPeriodMonthYearFrom by mutableStateOf("January\n2025")
    var billingPeriodDayTo by mutableStateOf("26")
    var billingPeriodMonthYearTo by mutableStateOf("February\n2025")

    var totalUnread by mutableStateOf("23")
    var totalUnreadProgress by mutableFloatStateOf(55f)
    var totalRead by mutableStateOf("5")
    var totalReadProgress by mutableFloatStateOf(20f)
    var totalPenalty by mutableStateOf("3")
    var totalPenaltyProgress by mutableFloatStateOf(100f)
    var penaltyCharge by mutableStateOf("₱25.00")
    var basicCharge by mutableStateOf("126.02")



    fun resetFields() {
        consumer = ""
        showDetails = false
        digitStates.forEach { it.value = "" }
        isChecked = false
    }
}

class ProfileViewModel : ViewModel() {
    var readerAccNo by mutableStateOf("123456")
    var readerName by mutableStateOf("Angela Evian Mae")

    var username by  mutableStateOf("aem")
    var accountNumber by  mutableStateOf("A12345")
    var areaOffice by  mutableStateOf("Poblacion Norte")
    var mobileNumber by  mutableStateOf("0912 405 9137")

}

class NotificationsViewModel : ViewModel() {
    var notifLabel by mutableStateOf("Success")
    var notifMessage by mutableStateOf("Data sync completed for all accounts at 12:39 PM PST, June 19, 2025. All field readings are uploaded.")
    var notifTime by  mutableStateOf("Just now")
}
