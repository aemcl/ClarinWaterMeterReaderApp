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
import com.google.firebase.firestore.FirebaseFirestoreException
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
            readingEventService.readingSavedEvents.collect { consumerId ->
                Log.d("ConsumerListViewModel", "Received reading event for consumer: $consumerId")
                refreshForConsumer(consumerId)
            }
        }
    }

    suspend fun getLatestReadingIdForConsumer(
        consumerId: String,
        billingPeriodFrom: Timestamp,
        billingPeriodTo: Timestamp
    ): String? {
        return try {
            val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
            val readingsSnapshot = db.collection("meterReadings")
                .whereEqualTo("consumerId", consumerId)
                .whereGreaterThanOrEqualTo("readingDate", billingPeriodFrom)
                .whereLessThanOrEqualTo("readingDate", billingPeriodTo)
                .orderBy("readingDate", Query.Direction.DESCENDING)
                .limit(1)
                .get(source)
                .await()
            readingsSnapshot.documents.firstOrNull()?.id
        } catch (e: Exception) {
            Log.e("ConsumerListViewModel", "Error fetching latest reading ID for $consumerId: ${e.message}")
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Log.e("ConsumerListViewModel", "Permission denied. Ensure user has Reader role.")
            }
            null
        }
    }

    fun fetchConsumers(meterReaderBarangay: String) {
        _isLoading.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val source = if (NetworkUtils.isNetworkAvailable(context)) Source.DEFAULT else Source.CACHE
                consumerRepository.searchConsumersByQuery("", meterReaderBarangay, source).onSuccess { consumers ->
                    _consumerList.value = consumers
                    Log.d("ConsumerListViewModel", "Fetched ${consumers.size} total consumers from source: $source")
                    updateFilteredLists(consumers, meterReaderBarangay)
                }.onFailure { e ->
                    _error.value = e.message ?: "Failed to fetch consumers"
                    clearConsumerLists()
                }
            } catch (e: Exception) {
                Log.e("ConsumerListViewModel", "Error fetching consumers: ${e.message}")
                if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.e("ConsumerListViewModel", "Permission denied. Ensure user has Reader role and correct barangay.")
                }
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
                            val barangay = userData.barangay
                            if (barangay.isNotBlank()) {
                                fetchConsumers(barangay)
                            } else {
                                _error.value = "User's barangay is not set"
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
            try {
                // Fetch billing period details from barangayBillingPeriods
                val billingPeriodSnapshot = db.collection("barangayBillingPeriods")
                    .document(meterReaderAreaOffice)
                    .get(source)
                    .await()

                if (!billingPeriodSnapshot.exists()) {
                    _error.value = "Billing period not found for barangay: $meterReaderAreaOffice"
                    clearConsumerLists()
                    return@withContext
                }

                val billingPeriodData = billingPeriodSnapshot.data
                val billingPeriodFrom = billingPeriodData?.get("startDate") as? Timestamp
                val billingPeriodTo = billingPeriodData?.get("dueDate") as? Timestamp
                if (billingPeriodFrom == null || billingPeriodTo == null) {
                    _error.value = "Invalid billing period data for barangay: $meterReaderAreaOffice"
                    clearConsumerLists()
                    return@withContext
                }

                // Fetch rates from globalSettings
                val settingsSnapshot = db.collection("globalSettings")
                    .document("setting")
                    .get(source)
                    .await()

                val waterMeterDetails = if (settingsSnapshot.exists()) {
                    val data = settingsSnapshot.data
                    val ratesByConsumerType = data?.get("ratesByConsumerType") as? Map<String, Any>
                    val updatedAt = data?.get("updatedAt") as? Timestamp
                    WaterMeterDetailsData(
                        lastRead = billingPeriodFrom,
                        dueDate = billingPeriodTo,
                        meterloanFee = 0.0,
                        penaltyCharge = 0.0,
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
                    _error.value = "Global settings not found"
                    clearConsumerLists()
                    return@withContext
                }

                val unread = mutableListOf<Consumer>()
                val read = mutableListOf<Consumer>()
                val penalty = mutableListOf<Consumer>()
                val readingIds = mutableMapOf<String, String>()

                // Process each consumer
                allConsumersInArea.forEach { consumer ->
                    try {
                        if (consumer.barangay.equals(meterReaderAreaOffice, ignoreCase = true)) {
                            // Use MeterReadingRepository to fetch readings from local DB or Firestore
                            val readingsResult = meterReadingRepository.getReadingsForConsumer(consumer.consumerId)
                            val latestReading = readingsResult.getOrNull()?.firstOrNull { reading ->
                                reading.readingDate.toDate().time in billingPeriodFrom.toDate().time..billingPeriodTo.toDate().time
                            }
                            if (latestReading == null) {
                                unread.add(consumer)
                            } else {
                                read.add(consumer.copy(readingID = latestReading.readingID))
                                readingIds[consumer.consumerId] = latestReading.readingID
                            }
                            if (consumer.otherCharges > 0) {
                                penalty.add(consumer.copy(readingID = latestReading?.readingID))
                            }
                        } else {
                            Log.d("ConsumerListViewModel", "Consumer ${consumer.consumerId} skipped, barangay ${consumer.barangay} does not match $meterReaderAreaOffice")
                        }
                    } catch (e: Exception) {
                        Log.e("ConsumerListViewModel", "Error processing readings for consumer ${consumer.consumerId}", e)
                    }
                }

                _unreadConsumers.value = unread
                _readConsumers.value = read
                _penaltyConsumers.value = penalty
                Log.d("ConsumerListViewModel", "Updated lists - Unread: ${unread.size}, Read: ${read.size}, Penalty: ${penalty.size}")
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to fetch billing period or global settings"
                Log.e("ConsumerListViewModel", "Error fetching data: ${e.message}")
                if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.e("ConsumerListViewModel", "Permission denied. Ensure user has Reader role.")
                }
            }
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

    private fun refreshForConsumer(consumerId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _currentUserData.value?.barangay?.let { areaOffice ->
                Log.d("ConsumerListViewModel", "Refreshing consumer lists for consumer: $consumerId in barangay: $areaOffice")
                fetchConsumers(areaOffice)
            } ?: run {
                Log.w("ConsumerListViewModel", "Cannot refresh: User barangay not available")
            }
        }
    }
}