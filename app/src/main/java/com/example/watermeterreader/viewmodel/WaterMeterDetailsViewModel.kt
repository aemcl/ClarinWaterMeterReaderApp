package com.example.watermeterreader.viewmodel

import android.util.Log.e
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject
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

    // Add a loading state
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
                    // Override billingPeriodFrom with current timestamp
                    firestoreData?.copy(billingPeriodFrom = Timestamp.now())
                } else {
                    // Default data with current timestamp for billingPeriodFrom
                    WaterMeterDetailsData(
                        billingPeriodFrom = Timestamp.now(),
                        billingPeriodTo = Timestamp.now(), // Will be updated by admin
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
}