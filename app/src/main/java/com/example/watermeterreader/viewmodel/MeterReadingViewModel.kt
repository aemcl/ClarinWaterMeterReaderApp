package com.example.watermeterreader.viewmodel

// import kotlinx.coroutines.tasks.await // Only if your repository directly exposes Task
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.SyncNotification
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.google.firebase.Timestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date
import javax.inject.Inject

sealed class SaveReadingStatus {
    object Idle : SaveReadingStatus()
    object Loading : SaveReadingStatus()
    object Success : SaveReadingStatus()
    data class Error(val message: String) : SaveReadingStatus()
}

@HiltViewModel
class MeterReadingViewModel @Inject constructor(
    private val meterReadingRepository: MeterReadingRepository,
    private val consumerRepository: ConsumerRepository
) : ViewModel() {

    private val _consumerForLatestReading = MutableStateFlow<Consumer?>(null)
    private val _waterDetailsForLatestReading = MutableStateFlow<WaterMeterDetailsData?>(null)

    private val _saveStatus = MutableStateFlow<SaveReadingStatus>(SaveReadingStatus.Idle)
    val saveStatus: StateFlow<SaveReadingStatus> = _saveStatus.asStateFlow()

    private val _currentMeterReadingDetails = MutableStateFlow<MeterReadingData?>(null)
    val currentMeterReadingDetails: StateFlow<MeterReadingData?> = _currentMeterReadingDetails.asStateFlow()

    private val _allMeterReadings = MutableStateFlow<List<MeterReadingData>>(emptyList())
    val allMeterReadings: StateFlow<List<MeterReadingData>> = _allMeterReadings.asStateFlow()

    // --- New State for Swipe to Refresh ---
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null) // For success/error messages
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _syncNotifications = MutableStateFlow<List<SyncNotification>>(emptyList())
    val syncNotifications: StateFlow<List<SyncNotification>> = _syncNotifications.asStateFlow()

    val unreadNotificationCount: StateFlow<Int> =
        _syncNotifications.combine(MutableStateFlow(0)) { notifications, _ -> // Dummy flow for combine
            notifications.count { !it.isRead }
        }.stateIn( // <--- Change to stateIn
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000), // Or another SharingStarted strategy
            initialValue = 0
        )
    init {
        // Fetch all readings when ViewModel is created
        fetchAllReadings()
    }

    fun prepareForNewReading(consumer: Consumer, waterDetails: WaterMeterDetailsData) {
        _consumerForLatestReading.value = consumer
        _waterDetailsForLatestReading.value = waterDetails
        _currentMeterReadingDetails.value = null // Clear previous details
        _saveStatus.value = SaveReadingStatus.Idle
    }

    fun recordNewReading(
        presentReadingValue: Int,
        readByUserId: String
    ) {
        val consumer = _consumerForLatestReading.value
        val waterDetails = _waterDetailsForLatestReading.value

        if (consumer == null || waterDetails == null) {
            _saveStatus.value = SaveReadingStatus.Error("Consumer or Water Details not prepared. Please search for a consumer first.")
            return
        }

        if (consumer.lastRecordedReading <= presentReadingValue) {
            _saveStatus.value = SaveReadingStatus.Error(
                "Present reading ($presentReadingValue) must be greater than the previous reading (${consumer.lastRecordedReading})."
            )
            return
        }
        _saveStatus.value = SaveReadingStatus.Loading

        val rateForThisReading = getRateForConsumer(consumer, waterDetails)

        val billAmountForCurrentPeriod = calculateBillForCurrentPeriod(
            presentReadingValue = presentReadingValue,
            previousReading = consumer.lastRecordedReading,
            rate = rateForThisReading,
            waterMeterDetails = waterDetails,
            consumerHasActiveLoan = consumer.meterloan > 0,
            consumerHasPenalty = consumer.otherCharges > 0
        )

        val newMeterReadingData = MeterReadingData(
            meterSerialNumber = consumer.meterSerialNumber,
            consumerName = consumer.consumerName,
            consumerAccountNumber = consumer.consumerAccountNumber,
            previousReading = consumer.lastRecordedReading,
            presentReading = presentReadingValue,
            cubicMeterUsed = consumer.lastRecordedReading - presentReadingValue,
            amount = billAmountForCurrentPeriod,
            readingDate = Timestamp.now(),
            readByUserId = readByUserId,
            ratePerCubicMeter = rateForThisReading
        )

        viewModelScope.launch {
            val consumerDocId = consumer.consumerAccountNumber
            val result = meterReadingRepository.saveReadingAndUpdateConsumer(
                newMeterReadingData,
                consumerDocId,
                presentReadingValue
            )

            result.fold(
                onSuccess = { savedMeterReadingDataFromRepo ->
                    _currentMeterReadingDetails.value = savedMeterReadingDataFromRepo
                    _saveStatus.value = SaveReadingStatus.Success
                    Log.d("MeterReadingViewModel", "Reading saved successfully. ID: ${savedMeterReadingDataFromRepo.readingID}")

                    _consumerForLatestReading.value = consumer.copy(
                        lastRecordedReading = presentReadingValue,
                        lastReadingDate = savedMeterReadingDataFromRepo.readingDate
                    )
                    // Refresh all readings after saving
                    fetchAllReadings()
                },
                onFailure = { exception ->
                    _saveStatus.value = SaveReadingStatus.Error(exception.message ?: "Failed to save reading.")
                    Log.e("MeterReadingViewModel", "Save reading failed", exception)
                }
            )
        }
    }

    private fun getRateForConsumer(consumer: Consumer, waterDetails: WaterMeterDetailsData): Double {
        return when (consumer.consumerType.trim().lowercase()) {
            "residential" -> waterDetails.rateResidential
            "commercial" -> waterDetails.rateCommercial
            "industrial" -> waterDetails.rateIndustrial
            "institutional" -> waterDetails.rateInstitutional
            else -> {
                Log.w("MeterReadingViewModel", "Unknown consumer type '${consumer.consumerType}', using basic charge.")
                waterDetails.basicCharge
            }
        }
    }

    private fun calculateBillForCurrentPeriod(
        presentReadingValue: Int,
        previousReading: Int,
        rate: Double,
        waterMeterDetails: WaterMeterDetailsData,
        consumerHasActiveLoan: Boolean,
        consumerHasPenalty: Boolean
    ): Double {
        val cubicMeterUsed = previousReading - presentReadingValue
        if (cubicMeterUsed < 0) {
            Log.e("CalculateBill", "Cubic meter used is negative. This is an invalid state.")
            return 0.0
        }
        var consumptionCharge = cubicMeterUsed * rate

        if (consumerHasActiveLoan) {
            consumptionCharge += waterMeterDetails.meterloanFee
        }
        if (consumerHasPenalty) {
            consumptionCharge += waterMeterDetails.penaltyCharge
        }

        return consumptionCharge
    }

    fun fetchLatestReadingDetailsForConsumer(consumerAccountNumber: String) {
        viewModelScope.launch {
            if (_consumerForLatestReading.value == null) {
                val result = consumerRepository.getConsumerByAccountNumber(consumerAccountNumber)
                result.fold(
                    onSuccess = { consumer ->
                        _consumerForLatestReading.value = consumer
                    },
                    onFailure = { e ->
                        Log.e("MeterReadingViewModel", "Failed to fetch consumer", e)
                    }
                )
            }

            val result = meterReadingRepository.getReadingsForConsumer(consumerAccountNumber)
            result.fold(
                onSuccess = { readingsList ->
                    val latestReading = readingsList.maxByOrNull { it.readingDate }
                    _currentMeterReadingDetails.value = latestReading
                    if (latestReading != null) {
                        Log.d("MeterReadingViewModel", "Fetched latest meter reading: ${latestReading.readingID}")
                    } else {
                        Log.d("MeterReadingViewModel", "No readings found for consumer $consumerAccountNumber")
                    }
                },
                onFailure = { exception ->
                    Log.e("MeterReadingViewModel", "Error fetching latest reading", exception)
                    _currentMeterReadingDetails.value = null
                }
            )
        }
    }

    fun resetSaveStatus() {
        _saveStatus.value = SaveReadingStatus.Idle
    }

    // Fetch all meter readings
    fun fetchAllReadings() {
        viewModelScope.launch {
            val result = meterReadingRepository.getAllReadings()
            result.fold(
                onSuccess = { readings ->
                    _allMeterReadings.value = readings
                    Log.d("MeterReadingViewModel", "Fetched ${readings.size} meter readings")
                },
                onFailure = { exception ->
                    Log.e("MeterReadingViewModel", "Error fetching all readings", exception)
                    _allMeterReadings.value = emptyList()
                }
            )
        }
    }

    fun refreshMeterReadings() {
        fetchAllReadings() // Simply call the existing logic
    }

    // Sort readings by date (client-side, as UI toggle)
    fun sortReadingsByDate(latestFirst: Boolean) {
        _allMeterReadings.value = if (latestFirst) {
            _allMeterReadings.value.sortedByDescending { it.readingDate }
        } else {
            _allMeterReadings.value.sortedBy { it.readingDate }
        }
    }

    // Clear all readings
    fun clearAllReadings() {
        viewModelScope.launch {
            val result = meterReadingRepository.deleteAllReadings()
            result.fold(
                onSuccess = {
                    _allMeterReadings.value = emptyList()
                    Log.d("MeterReadingViewModel", "All readings cleared successfully")
                },
                onFailure = { exception ->
                    Log.e("MeterReadingViewModel", "Error clearing all readings", exception)
                }
            )
        }
    }

    fun uploadPendingReadings() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            try {
                kotlinx.coroutines.delay(2000) // Simulate sync
                val success = Math.random() > 0.3 // Simulate success/failure

                if (success) {
                    val successMessage = "Data sync completed successfully at ${Date()}."
                    _syncMessage.value = successMessage
                    addNotification(
                        title = "Sync Successful",
                        message = "All field readings have been uploaded.",
                        isSuccess = true
                    )
                } else {
                    val errorMessage = "Data sync failed. Please check your connection and try again."
                    _syncMessage.value = errorMessage
                    addNotification(
                        title = "Sync Failed",
                        message = "Could not upload field readings. Please try again.",
                        isSuccess = false
                    )
                }
            } catch (e: Exception) {
                val errorMessage = "An error occurred during sync: ${e.message}"
                _syncMessage.value = errorMessage
                addNotification(
                    title = "Sync Error",
                    message = "An unexpected error occurred during synchronization.",
                    isSuccess = false
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun addNotification(title: String, message: String, isSuccess: Boolean) {
        val newNotification = SyncNotification(
            title = title,
            message = message,
            isSuccess = isSuccess,
            isRead = false // New notifications are unread by default
        )
        _syncNotifications.update { currentNotifications ->
            listOf(newNotification) + currentNotifications
        }
    }

    fun markAllNotificationsAsRead() {
        _syncNotifications.update { currentNotifications ->
            currentNotifications.map { it.copy(isRead = true) }
        }
        // The unreadNotificationCount will automatically update due to the combine operator
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun clearAllNotifications() {
        _syncNotifications.value = emptyList()
    }

}