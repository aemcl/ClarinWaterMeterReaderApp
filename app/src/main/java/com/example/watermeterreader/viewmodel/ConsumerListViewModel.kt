package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.UserRepository
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class ConsumerListViewModel @Inject constructor(
    private val db: FirebaseFirestore,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _consumerList = MutableStateFlow<List<Consumer>>(emptyList())
    val consumerList: StateFlow<List<Consumer>> = _consumerList.asStateFlow()

    private val _unreadConsumers = MutableStateFlow<List<Consumer>>(emptyList())
    val unreadConsumers: StateFlow<List<Consumer>> = _unreadConsumers.asStateFlow()

    private val _readConsumers = MutableStateFlow<List<Consumer>>(emptyList())
    val readConsumers: StateFlow<List<Consumer>> = _readConsumers.asStateFlow()

    private val _penaltyConsumers = MutableStateFlow<List<Consumer>>(emptyList())
    val penaltyConsumers: StateFlow<List<Consumer>> = _penaltyConsumers.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentUserData = MutableStateFlow<UserData?>(null)

    init {
        observeCurrentUserAndFetchConsumers()
    }
    private fun observeCurrentUserAndFetchConsumers() {
        viewModelScope.launch {
            val userEmail = userRepository.getCurrentUserEmail()
            if (userEmail != null) {
                val userResult = userRepository.fetchUserDataByEmail(userEmail)
                userResult.fold(
                    onSuccess = { userData ->
                        _currentUserData.value = userData
                        if (userData != null) {
                            val areaOffice = userData.areaOffice
                            if (areaOffice.isNotBlank()) {
                                fetchConsumers(areaOffice)
                            } else {
                                _error.value = "User's area office is not set"
                                clearConsumerLists()
                            }
                        } else {
                            _error.value = "User data not found for current user."
                            clearConsumerLists()
                        }
                    },
                    onFailure = {
                        _error.value = "Failed to fetch user data: ${it.message}"
                        clearConsumerLists()
                    }
                )
            } else {
                _error.value = "User not authenticated. Cannot fetch consumers."
                clearConsumerLists()
            }
        }
    }

    fun refreshConsumers() {
        observeCurrentUserAndFetchConsumers()
    }

    private fun clearConsumerLists() {
        _consumerList.value = emptyList()
        _unreadConsumers.value = emptyList()
        _readConsumers.value = emptyList()
        _penaltyConsumers.value = emptyList()
    }

    fun fetchConsumers(meterReaderAreaOffice: String) {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val consumerSnapshot = db.collection("consumers")
                    .whereEqualTo("serviceAddress", meterReaderAreaOffice)
                    .get()
                    .await()
                val consumersInAreaOffice = consumerSnapshot.toObjects(Consumer::class.java)
                Log.d("ConsumerListViewModel", "Fetched ${consumersInAreaOffice.size} total consumers.")
                _consumerList.value = consumersInAreaOffice
                updateFilteredLists(consumersInAreaOffice, meterReaderAreaOffice)
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to fetch consumers"
                clearConsumerLists()
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun updateFilteredLists(allConsumersInArea: List<Consumer>, meterReaderAreaOffice: String) {
        val waterMeterDetailsSnapshot = db.collection("waterMeterDetails")
            .document("VGidpT3dQEvPJmOw3U5n")
            .get()
            .await()
        val waterMeterDetails = waterMeterDetailsSnapshot.toObject(WaterMeterDetailsData::class.java)
            ?: run {
                _error.value = "Water meter details not found"
                return
            }

        val billingPeriodFrom = waterMeterDetails.billingPeriodFrom
        val billingPeriodTo = waterMeterDetails.billingPeriodTo

        Log.d("ConsumerListViewModel", "updateFilteredLists - Billing Period From: $billingPeriodFrom, To: $billingPeriodTo")

        val unread = mutableListOf<Consumer>()
        val read = mutableListOf<Consumer>()
        val penalty = mutableListOf<Consumer>()

        Log.d("ConsumerListViewModel", "updateFilteredLists - Processing ${allConsumersInArea.size} consumers for area: $meterReaderAreaOffice")

        allConsumersInArea.forEach { consumer ->
            if (consumer.serviceAddress.contains(meterReaderAreaOffice, ignoreCase = true) || consumer.serviceAddress.contains(meterReaderAreaOffice, ignoreCase = true)) {
                val readingsSnapshot = db.collection("meterReadings")
                    .whereEqualTo("consumerAccountNumber", consumer.consumerAccountNumber)
                    .whereGreaterThanOrEqualTo("readingDate", billingPeriodFrom)
                    .whereLessThanOrEqualTo("readingDate", billingPeriodTo)
                    .get()
                    .await()
                val readings = readingsSnapshot.toObjects(MeterReadingData::class.java)
                Log.d("ConsumerListViewModel", "updateFilteredLists - Found ${readings.size} readings for ${consumer.consumerAccountNumber}")

                if (readings.isEmpty()) {
                    Log.d("ConsumerListViewModel", "updateFilteredLists - Adding ${consumer.consumerAccountNumber} to UNREAD")
                    unread.add(consumer)
                } else {
                    Log.d("ConsumerListViewModel", "updateFilteredLists - Adding ${consumer.consumerAccountNumber} to READ")
                    read.add(consumer)
                }
                if (consumer.otherCharges > 0) {
                    penalty.add(consumer)
                }
            }
        }

        _unreadConsumers.value = unread
        _readConsumers.value = read
        _penaltyConsumers.value = penalty

        Log.d("ConsumerListViewModel", "Unread: ${unread.size}, Read: ${read.size}, Penalty: ${penalty.size}")
    }
}