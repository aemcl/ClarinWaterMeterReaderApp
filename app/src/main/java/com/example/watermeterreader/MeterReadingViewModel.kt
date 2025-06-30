package com.example.watermeterreader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class MeterReadingViewModel : ViewModel() {
    var consumer by mutableStateOf("")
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

    fun resetFields() {
        consumer = ""
        showDetails = false
        digitStates.forEach { it.value = "" }
        isChecked = false
    }
}