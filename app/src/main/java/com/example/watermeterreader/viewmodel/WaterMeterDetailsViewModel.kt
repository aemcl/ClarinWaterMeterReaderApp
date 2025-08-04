package com.example.watermeterreader.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class WaterMeterDetailsViewModel @Inject constructor(
    private val db: FirebaseFirestore
) : ViewModel() {

    private val _waterMeterDetails = MutableStateFlow<WaterMeterDetailsData?>(null)
    val waterMeterDetails: StateFlow<WaterMeterDetailsData?> = _waterMeterDetails.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        getWaterMeterDetails()
    }

    fun getWaterMeterDetails() {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val documentSnapshot = db.collection("globalSettings")
                    .document("settings")
                    .get(Source.DEFAULT) // Use Source.SERVER to ensure fresh data
                    .await()
                val details = if (documentSnapshot.exists()) {
                    val data = documentSnapshot.data
                    val ratesByConsumerType = data?.get("ratesByConsumerType") as? Map<String, Any>
                    val updatedAt = data?.get("updatedAt") as? Timestamp

                    WaterMeterDetailsData(
                        lastRead = Timestamp.now(), // Adjust if sourced elsewhere
                        dueDate = Timestamp.now(),  // Adjust if sourced elsewhere
                        meterloanFee = 0.0,         // Adjust if sourced elsewhere
                        penaltyCharge = 0.0,        // Adjust if sourced elsewhere
                        rateResidential = (ratesByConsumerType?.get("residential") as? Map<String, Any>)?.get("waterRate") as? Double ?: 0.0,
                        rateCommercial = (ratesByConsumerType?.get("commercial") as? Map<String, Any>)?.get("waterRate") as? Double ?: 0.0,
                        rateIndustrial = (ratesByConsumerType?.get("industrial") as? Map<String, Any>)?.get("waterRate") as? Double ?: 0.0,
                        rateInstitutional = (ratesByConsumerType?.get("institutional") as? Map<String, Any>)?.get("waterRate") as? Double ?: 0.0,
                        penaltyResidential = (ratesByConsumerType?.get("residential") as? Map<String, Any>)?.get("penaltyRate") as? Double ?: 0.0,
                        penaltyCommercial = (ratesByConsumerType?.get("commercial") as? Map<String, Any>)?.get("penaltyRate") as? Double ?: 0.0,
                        penaltyIndustrial = (ratesByConsumerType?.get("industrial") as? Map<String, Any>)?.get("penaltyRate") as? Double ?: 0.0,
                        penaltyInstitutional = (ratesByConsumerType?.get("institutional") as? Map<String, Any>)?.get("penaltyRate") as? Double ?: 0.0,
                        updatedAt = updatedAt
                    )
                } else {
                    WaterMeterDetailsData() // Use no-arg constructor for defaults
                }
                _waterMeterDetails.value = details
                _error.value = if (details == null) "Water meter details not found" else null
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to fetch water meter details"
                _waterMeterDetails.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }
}