package com.example.watermeterreader.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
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
        getWaterMeterDetailsByID()
    }

    fun getWaterMeterDetailsByID() {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val documentSnapshot = db.collection("waterMeterDetails")
                    .document("VGidpT3dQEvPJmOw3U5n")
                    .get()
                    .await()
                val details = if (documentSnapshot.exists()) {
                    val firestoreData = documentSnapshot.toObject(WaterMeterDetailsData::class.java)
                    firestoreData?.copy(billingPeriodFrom = Timestamp.now())
                } else {
                    WaterMeterDetailsData(
                        billingPeriodFrom = Timestamp.now(),
                        billingPeriodTo = Timestamp.now(),
                        meterloanFee = 0.0,
                        penaltyCharge = 0.0,
                        rateResidential = 0.0,
                        rateCommercial = 0.0,
                        rateIndustrial = 0.0,
                        rateInstitutional = 0.0,
                        basicCharge = 0.0
                    )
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

    fun getWaterMeterDetailsByConsumerAccountNumber(accountNumber: String) {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                // Assume a field in consumers collection links to waterMeterDetails ID
                val consumerSnapshot = db.collection("consumers")
                    .whereEqualTo("consumerAccountNumber", accountNumber)
                    .limit(1)
                    .get()
                    .await()
                val waterMeterId = consumerSnapshot.documents.firstOrNull()?.getString("waterMeterId")
                    ?: "VGidpT3dQEvPJmOw3U5n" // Fallback to default ID
                val documentSnapshot = db.collection("waterMeterDetails")
                    .document(waterMeterId)
                    .get()
                    .await()
                val details = if (documentSnapshot.exists()) {
                    documentSnapshot.toObject(WaterMeterDetailsData::class.java)
                } else {
                    WaterMeterDetailsData()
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