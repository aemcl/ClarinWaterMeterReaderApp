package com.example.watermeterreader.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.ReadingEventService
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.repository.UserRepository
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ConsumerListViewModel @Inject constructor(
    private val db: FirebaseFirestore,
    private val userRepository: UserRepository,
    private val context: Context,
    private val consumerRepository: ConsumerRepository,
    private val meterReadingRepository: MeterReadingRepository,
    private val readingEventService: ReadingEventService
) : ViewModel() {
    private val _consumerList = MutableStateFlow<List<Consumer>>(emptyList())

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
        viewModelScope.launch(Dispatchers.IO) {
            observeCurrentUserAndFetchConsumers()
            // Observe reading events
            readingEventService.readingSavedEvents.collect { consumerAccountNumber ->
                Log.d("ConsumerListViewModel", "Received reading event for consumer: $consumerAccountNumber")
                refreshForConsumer(consumerAccountNumber)
            }
        }
    }

    suspend fun getLatestReadingIdForConsumer(
        consumerAccountNumber: String,
        billingPeriodFrom: Timestamp,
        billingPeriodTo: Timestamp
    ): String? {
        return try {
            val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
            val readingsSnapshot = db.collection("meterReadings")
                .whereEqualTo("consumerAccountNumber", consumerAccountNumber)
                .whereGreaterThanOrEqualTo("readingDate", billingPeriodFrom)
                .whereLessThanOrEqualTo("readingDate", billingPeriodTo)
                .orderBy("readingDate", Query.Direction.DESCENDING)
                .limit(1)
                .get(source)
                .await()
            readingsSnapshot.documents.firstOrNull()?.id
        } catch (e: Exception) {
            Log.e("ConsumerListViewModel", "Error fetching latest reading ID for $consumerAccountNumber", e)
            null
        }
    }

    fun fetchConsumers(meterReaderAreaOffice: String) {
        _isLoading.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
                consumerRepository.searchConsumersByQuery("", meterReaderAreaOffice, source).onSuccess { consumers ->
                    _consumerList.value = consumers
                    Log.d("ConsumerListViewModel", "Fetched ${consumers.size} total consumers from source: $source")
                    updateFilteredLists(consumers, meterReaderAreaOffice)
                }.onFailure { e ->
                    _error.value = e.message ?: "Failed to fetch consumers"
                    clearConsumerLists()
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to fetch consumers"
                clearConsumerLists()
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun observeCurrentUserAndFetchConsumers() {
        withContext(Dispatchers.IO) {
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

    private suspend fun updateFilteredLists(allConsumersInArea: List<Consumer>, meterReaderAreaOffice: String) {
        withContext(Dispatchers.IO) {
            val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
            val waterMeterDetailsSnapshot = db.collection("waterMeterDetails")
                .document("VGidpT3dQEvPJmOw3U5n")
                .get(source)
                .await()
            val waterMeterDetails = waterMeterDetailsSnapshot.toObject(WaterMeterDetailsData::class.java)
                ?: run {
                    _error.value = "Water meter details not found"
                    Log.e("ConsumerListViewModel", "Water meter details not found for document VGidpT3dQEvPJmOw3U5n")
                    return@withContext
                }

            val billingPeriodFrom = waterMeterDetails.billingPeriodFrom
            val billingPeriodTo = waterMeterDetails.billingPeriodTo
            val unread = mutableListOf<Consumer>()
            val read = mutableListOf<Consumer>()
            val penalty = mutableListOf<Consumer>()
            val readingIds = mutableMapOf<String, String>()

            // Process each consumer
            allConsumersInArea.forEach { consumer ->
                try {
                    if (consumer.serviceAddress.contains(meterReaderAreaOffice, ignoreCase = true)) {
                        // Use MeterReadingRepository to fetch readings from local DB or Firestore
                        val readingsResult = meterReadingRepository.getReadingsForConsumer(consumer.consumerAccountNumber)
                        val latestReading = readingsResult.getOrNull()?.firstOrNull { reading ->
                            reading.readingDate.toDate().time in billingPeriodFrom.toDate().time..billingPeriodTo.toDate().time
                        }
                        if (latestReading == null) {
                            unread.add(consumer)
                        } else {
                            read.add(consumer.copy(readingID = latestReading.readingID))
                            readingIds[consumer.consumerAccountNumber] = latestReading.readingID
                        }
                        if (consumer.otherCharges > 0) {
                            penalty.add(consumer.copy(readingID = latestReading?.readingID))
                        }
                    } else {
                        Log.d("ConsumerListViewModel", "Consumer ${consumer.consumerAccountNumber} skipped, serviceAddress ${consumer.serviceAddress} does not match $meterReaderAreaOffice")
                    }
                } catch (e: Exception) {
                    Log.e("ConsumerListViewModel", "Error processing readings for consumer ${consumer.consumerAccountNumber}", e)
                }
            }

            _unreadConsumers.value = unread
            _readConsumers.value = read
            _penaltyConsumers.value = penalty
            Log.d("ConsumerListViewModel", "Updated lists - Unread: ${unread.size}, Read: ${read.size}, Penalty: ${penalty.size}")
        }
    }

    private fun clearConsumerLists() {
        _consumerList.value = emptyList()
        _unreadConsumers.value = emptyList()
        _readConsumers.value = emptyList()
        _penaltyConsumers.value = emptyList()
    }

    fun refreshConsumers() {
        viewModelScope.launch(Dispatchers.IO) {
            observeCurrentUserAndFetchConsumers()
        }
    }

    private fun refreshForConsumer(consumerAccountNumber: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _currentUserData.value?.areaOffice?.let { areaOffice ->
                Log.d("ConsumerListViewModel", "Refreshing consumer lists for consumer: $consumerAccountNumber in area: $areaOffice")
                fetchConsumers(areaOffice)
            } ?: run {
                Log.w("ConsumerListViewModel", "Cannot refresh: User area office not available")
            }
        }
    }
}