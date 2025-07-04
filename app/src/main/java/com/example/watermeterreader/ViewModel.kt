package com.example.watermeterreader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class ViewModel : ViewModel() {
    var showDetails by mutableStateOf(false)
    val digitStates = List(7) { mutableStateOf("") }
    var isChecked by mutableStateOf(false)

    fun resetFields() {
//        consumer = ""
        showDetails = false
        digitStates.forEach { it.value = "" }
        isChecked = false
    }
}
