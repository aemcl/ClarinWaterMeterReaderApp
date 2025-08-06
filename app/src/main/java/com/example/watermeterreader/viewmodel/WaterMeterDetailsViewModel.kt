package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.UserRepository
import com.example.watermeterreader.utils.NetworkUtils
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
    private val db: FirebaseFirestore,
    private val userRepository: UserRepository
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
                val userEmail = userRepository.getCurrentUserEmail()
                if (userEmail == null) {
                    _error.value = "User not logged in"
                    _waterMeterDetails.value = null
                    _isLoading.value = false
                    return@launch
                }

                val userResult = userRepository.fetchUserDataByEmail(userEmail)
                if (userResult.isFailure) {
                    _error.value = "Failed to fetch user data: ${userResult.exceptionOrNull()?.message}"
                    _waterMeterDetails.value = null
                    _isLoading.value = false
                    return@launch
                }

                val userData = userResult.getOrNull()
                val barangay = userData?.barangay
                if (barangay.isNullOrBlank()) {
                    _error.value = "User barangay not set"
                    _waterMeterDetails.value = null
                    _isLoading.value = false
                    return@launch
                }

                val source = if (NetworkUtils.isNetworkAvailable(db.app.applicationContext)) Source.DEFAULT else Source.CACHE
                val billingPeriodSnapshot = db.collection("barangayBillingPeriods")
                    .document(barangay)
                    .get(source)
                    .await()

                if (!billingPeriodSnapshot.exists()) {
                    _error.value = "Billing period not found for barangay: $barangay"
                    _waterMeterDetails.value = null
                    _isLoading.value = false
                    return@launch
                }

                val billingPeriodData = billingPeriodSnapshot.data
                val startDate = billingPeriodData?.get("startDate") as? Timestamp
                val dueDate = billingPeriodData?.get("dueDate") as? Timestamp
                if (startDate == null || dueDate == null) {
                    _error.value = "Invalid billing period data for barangay: $barangay"
                    _waterMeterDetails.value = null
                    _isLoading.value = false
                    return@launch
                }

                val settingsSnapshot = db.collection("globalSettings")
                    .document("setting")
                    .get(source)
                    .await()

                if (settingsSnapshot.exists()) {
                    val data = settingsSnapshot.data
                    val ratesByConsumerType = data?.get("ratesByConsumerType") as? Map<String, Any>
                    Log.d("WaterMeterDetailsViewModel", "Fetched rates: $ratesByConsumerType")

                    // Safely convert rates to Double
                    fun getRate(type: String, key: String): Double {
                        val rateMap = ratesByConsumerType?.get(type) as? Map<String, Any>
                        val value = rateMap?.get(key)
                        return when (value) {
                            is Double -> value
                            is Long -> value.toDouble()
                            is Int -> value.toDouble()
                            else -> {
                                Log.e("WaterMeterDetailsViewModel", "Invalid $key for $type: $value")
                                0.0
                            }
                        }
                    }

                    val details = WaterMeterDetailsData(
                        lastRead = startDate,
                        dueDate = dueDate,
                        meterloanFee = 0.0,
                        penaltyCharge = 0.0,
                        rateResidential = getRate("residential", "waterRate"),
                        rateCommercial = getRate("commercial", "waterRate"),
                        rateIndustrial = getRate("industrial", "waterRate"),
                        rateInstitutional = getRate("institutional", "waterRate"),
                        penaltyResidential = getRate("residential", "penaltyRate"),
                        penaltyCommercial = getRate("commercial", "penaltyRate"),
                        penaltyIndustrial = getRate("industrial", "penaltyRate"),
                        penaltyInstitutional = getRate("institutional", "penaltyRate"),
                        updatedAt = data?.get("updatedAt") as? Timestamp
                    )
                    Log.d("WaterMeterDetailsViewModel", "Created WaterMeterDetailsData: $details")
                    _waterMeterDetails.value = details
                    _error.value = null
                } else {
                    _error.value = "Global settings not found"
                    _waterMeterDetails.value = null
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to fetch water meter details"
                _waterMeterDetails.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }
}