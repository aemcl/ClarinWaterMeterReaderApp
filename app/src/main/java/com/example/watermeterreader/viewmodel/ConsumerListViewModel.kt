package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.UserRepository
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.toObjects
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

    // To hold the current user data observed from UserRepository
    private val _currentUserData = MutableStateFlow<UserData?>(null)

    init {
        observeCurrentUserAndFetchConsumers()
    }
    private fun observeCurrentUserAndFetchConsumers() {
        viewModelScope.launch {
            // Option 1: Collect user data changes from UserRepository
            // This is useful if user data can change while this ViewModel is active
            // However, your UserViewModel fetches once on init.
            // Let's assume for ConsumerListViewModel, we need the current user data
            // at the time of its initialization or when explicitly refreshed.

            // Get the current user's email
            val userEmail = userRepository.getCurrentUserEmail()
            if (userEmail != null) {
                // Fetch user data directly using the repository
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

    // You might need a way to refresh if user logs in/out while this screen is visible
    // or if UserViewModel re-fetches user data and this VM needs to react.
    // For now, this focuses on the initial fetch.
    fun refreshUserDataAndConsumers() {
        observeCurrentUserAndFetchConsumers()
    }


    private fun clearConsumerLists() {
        _consumerList.value = emptyList()
        _unreadConsumers.value = emptyList()
        _readConsumers.value = emptyList()
        _penaltyConsumers.value = emptyList()
    }


    private fun fetchConsumers(areaOffice: String) {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val consumerSnapshot = db.collection("consumers")
                    .whereEqualTo("areaOffice", areaOffice)
                    .get()
                    .await()
                val consumers = consumerSnapshot.toObjects(Consumer::class.java)
                _consumerList.value = consumers
                updateFilteredLists(consumers, areaOffice)
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to fetch consumers"
                clearConsumerLists()
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun updateFilteredLists(consumers: List<Consumer>, areaOffice: String) {
        // This part needs access to billingPeriodFrom and billingPeriodTo
        // Consider if these details should also come from a repository or be passed
        val waterMeterDetailsSnapshot = db.collection("waterMeterDetails")
            .document("VGidpT3dQEvPJmOw3U5n") // Be careful with hardcoded document IDs
            .get()
            .await()
        val waterMeterDetails = waterMeterDetailsSnapshot.toObject(WaterMeterDetailsData::class.java)
            ?: run {
                _error.value = "Water meter details not found"
                return
            }

        val billingPeriodFrom = waterMeterDetails.billingPeriodFrom
        val billingPeriodTo = waterMeterDetails.billingPeriodTo

        val unread = mutableListOf<Consumer>()
        val read = mutableListOf<Consumer>()
        val penalty = mutableListOf<Consumer>()

        consumers.forEach { consumer ->
            // Check if consumer serviceAddress *matches* (not contains, if it's an exact field) the areaOffice from user data
            // If areaOffice is a sub-string, then 'contains' is fine.
            if (consumer.serviceAddress.equals(areaOffice, ignoreCase = true) || consumer.serviceAddress.contains(areaOffice, ignoreCase = true)) {
                val readingsSnapshot = db.collection("meterReadings")
                    .whereEqualTo("consumerAccountNumber", consumer.consumerAccountNumber)
                    .whereGreaterThanOrEqualTo("readingDate", billingPeriodFrom)
                    .whereLessThanOrEqualTo("readingDate", billingPeriodTo)
                    .get()
                    .await()
                val readings = readingsSnapshot.toObjects(MeterReadingData::class.java)

                if (readings.isEmpty()) {
                    unread.add(consumer)
                } else {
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