package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.toObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MeterReadingViewModel: ViewModel() {
    private val _meterReading = MutableStateFlow<MeterReadingData?>(null)
    var meterReading = _meterReading.asStateFlow()

    private val db = FirebaseFirestore.getInstance()

    // Fetch the latest meter reading for a consumer from Firestore
    fun getMeterReadingByConsumer(consumerAccountNumber: Int) {
        viewModelScope.launch {
            try {
                // Query "meterReadings" collection for the latest reading
                val querySnapshot = db.collection("meterReadings")
                    .whereEqualTo("consumerAccountNumber", consumerAccountNumber)
                    .orderBy("timestamp", Query.Direction.DESCENDING) // Newest first
                    .limit(1) // Get only the latest
                    .get()
                    .await()

                // Set the latest reading or default if none found
                _meterReading.value = if (!querySnapshot.isEmpty) {
                    querySnapshot.documents.first().toObject(MeterReadingData::class.java)
                } else {
                    MeterReadingData()
                }
                Log.d("MeterReadingViewModel", "Fetched meter reading: ${_meterReading.value}")
            } catch (e: Exception) {
                Log.e("MeterReadingViewModel", "Error fetching meter reading", e)
                _meterReading.value = MeterReadingData()
            }
        }
    }

    // Save the meter reading to Firestore
    fun saveMeterReading(
        consumerAccountNumber: Int,
        presentReading: Int,
        previousReading: Int,
        waterMeterDetailsViewModel: WaterMeterDetailsViewModel
    ) {
        viewModelScope.launch {
            try {
                // Get water meter details from WaterMeterDetailsViewModel
                val waterMeterDetails = waterMeterDetailsViewModel.waterMeterDetails.value
                    ?: throw IllegalStateException("Water meter details not available")

                // Calculate cubic meter used
                val cubicMeterUsed = previousReading - presentReading
                if (cubicMeterUsed < 0) {
                    throw IllegalStateException("Present reading cannot greater than previous reading")
                }

                // Calculate amount using the provided formula
                val amount = calculateAmount(cubicMeterUsed, waterMeterDetails)

                // Create MeterReadingData object
                val meterReadingData = MeterReadingData(
                    consumerAccountNumber = consumerAccountNumber,
                    presentReading = presentReading,
                    cubicMeterUsed = cubicMeterUsed,
                    amount = amount,
                    timestamp = System.currentTimeMillis()
                )

                // Save to "meterReadings" with auto-generated ID
                db.collection("meterReaderInput")
                    .add(meterReadingData)
                    .await()

                // Update state
                _meterReading.value = meterReadingData
                Log.d("MeterReadingViewModel", "Reading saved successfully: $meterReadingData")
            } catch (e: Exception) {
                Log.e("MeterReadingViewModel", "Error saving reading", e)
            }
        }
    }

    // Calculate bill amount
    private fun calculateAmount(cubicMeterUsed: Int, waterMeterDetails: WaterMeterDetailsData): Float {
        return (cubicMeterUsed * waterMeterDetails.basicCharge) + waterMeterDetails.meterloan + waterMeterDetails.otherCharges
    }
}