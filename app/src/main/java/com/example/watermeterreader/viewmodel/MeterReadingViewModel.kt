package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.SyncNotification
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.repository.NotificationRepository
import com.example.watermeterreader.repository.UserRepository
import com.google.firebase.Timestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class SaveReadingStatus {
    object Idle : SaveReadingStatus()
    object Loading : SaveReadingStatus()
    data class Success(val reading: MeterReadingData) : SaveReadingStatus()
    data class Error(val message: String) : SaveReadingStatus()
}
enum class SortOrder{
    LATEST_FIRST,
    OLDEST_FIRST
}
@HiltViewModel
class MeterReadingViewModel @Inject constructor(
    private val meterReadingRepository: MeterReadingRepository,
    private val workManager: WorkManager,
    private val userRepository: UserRepository,
    private val notificationRepository: NotificationRepository,
    private val consumerRepository: ConsumerRepository
) : ViewModel() {
    private var currentConsumer: Consumer? = null
    private var currentWaterDetails: WaterMeterDetailsData? = null

    private val _consumerForLatestReading = MutableStateFlow<Consumer?>(null)
    private val _waterDetailsForLatestReading = MutableStateFlow<WaterMeterDetailsData?>(null)
    private val _saveStatus = MutableStateFlow<SaveReadingStatus>(SaveReadingStatus.Idle)
    val saveStatus: StateFlow<SaveReadingStatus> = _saveStatus.asStateFlow()
    private val _currentMeterReadingDetails = MutableStateFlow<MeterReadingData?>(null)
    val currentMeterReadingDetails: StateFlow<MeterReadingData?> = _currentMeterReadingDetails.asStateFlow()
    private val _rawMeterReadings = MutableStateFlow<List<MeterReadingData>>(emptyList())
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()
    private val _historySortOrder = MutableStateFlow(SortOrder.LATEST_FIRST)
    val historySortOrder: StateFlow<SortOrder> = _historySortOrder.asStateFlow()
    private val _notificationsSortOrder = MutableStateFlow(SortOrder.LATEST_FIRST)
    val notificationsSortOrder: StateFlow<SortOrder> = _notificationsSortOrder.asStateFlow()

    val allMeterReadings: StateFlow<List<MeterReadingData>> =
        combine(_rawMeterReadings, _historySortOrder) { readings, sortOrder ->
            Log.d("MeterReadingVM", "Sorting history with order: $sortOrder. Original count: ${readings.size}")
            when (sortOrder) {
                SortOrder.LATEST_FIRST -> readings.sortedByDescending { it.readingDate.toDate() }
                SortOrder.OLDEST_FIRST -> readings.sortedBy { it.readingDate.toDate() }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val syncNotifications: StateFlow<List<SyncNotification>> =
        notificationRepository.getNotificationsForCurrentUser()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val unreadNotificationCount: StateFlow<Int> =
        notificationRepository.getUnreadNotificationCountForCurrentUser()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0
            )

    init {
        fetchReadingsBasedOnUserArea()
    }

    fun prepareForNewReading(consumer: Consumer, waterDetails: WaterMeterDetailsData) {
        _consumerForLatestReading.value = consumer
        _waterDetailsForLatestReading.value = waterDetails
        _currentMeterReadingDetails.value = null
        _saveStatus.value = SaveReadingStatus.Idle
        currentConsumer = consumer
        currentWaterDetails = waterDetails
    }

    fun recordNewReading(presentReadingValue: Int) {
        val consumer = currentConsumer ?: run {
            _saveStatus.value = SaveReadingStatus.Error("Consumer details missing.")
            return
        }
        val waterDetails = currentWaterDetails ?: run {
            _saveStatus.value = SaveReadingStatus.Error("Water details missing.")
            return
        }
        val actualUserId = userRepository.getCurrentUserId() ?: run {
            Log.e("MeterReadingVM", "Cannot record reading: User ID not found")
            _saveStatus.value = SaveReadingStatus.Error("User not logged in")
            return
        }

        viewModelScope.launch {
            if (_saveStatus.value == SaveReadingStatus.Loading) {
                Log.w("MeterReadingVM", "recordNewReading: Already processing a reading, ignoring new request")
                return@launch
            }
            _saveStatus.value = SaveReadingStatus.Loading
            Log.d("MeterReadingVM", "Starting to record reading for consumer: ${consumer.consumerName}, reading: $presentReadingValue")

            val cubicMeterUsed = consumer.lastRecordedReading - presentReadingValue
            if (cubicMeterUsed < 0 && presentReadingValue > consumer.lastRecordedReading) {
                _saveStatus.value = SaveReadingStatus.Error("Invalid reading: present reading is greater than previous reading")
                Log.e("MeterReadingVM", "Invalid reading: present=$presentReadingValue, previous=${consumer.lastRecordedReading}")
                return@launch
            }
            val actualCubicMeterUsed = if (consumer.lastRecordedReading >= presentReadingValue) {
                consumer.lastRecordedReading - presentReadingValue
            } else {
                0
            }

            val rate = when (consumer.consumerType.lowercase()) {
                "residential" -> waterDetails.rateResidential
                "commercial" -> waterDetails.rateCommercial
                "industrial" -> waterDetails.rateIndustrial
                "institutional" -> waterDetails.rateInstitutional
                else -> waterDetails.basicCharge
            }
            val amount = actualCubicMeterUsed * rate + consumer.meterloan + consumer.otherCharges

            val readingToSave = MeterReadingData(
                readingID = "",
                consumerName = consumer.consumerName,
                meterSerialNumber = consumer.meterSerialNumber,
                consumerAccountNumber = consumer.consumerAccountNumber,
                serviceAddress = consumer.serviceAddress,
                previousReading = consumer.lastRecordedReading,
                presentReading = presentReadingValue,
                cubicMeterUsed = actualCubicMeterUsed,
                amount = amount,
                readingDate = Timestamp.now(),
                readByUserId = actualUserId,
                ratePerCubicMeter = rate
            )

            meterReadingRepository.saveReadingAndUpdateConsumer(
                meterReadingData = readingToSave,
                consumerDocumentId = consumer.consumerAccountNumber,
                newLastRecordedReadingForConsumer = presentReadingValue
            ).onSuccess { savedReading ->
                _currentMeterReadingDetails.value = savedReading
                if (savedReading.readingID.isNotBlank()) {
                    _saveStatus.value = SaveReadingStatus.Success(savedReading)
                    Log.d("MeterReadingVM", "Reading processing successful. ID: ${savedReading.readingID}, Synced: ${savedReading.readingID != "" && !savedReading.readingID.contains("-")}")
                    // Refresh consumer data after save
                    consumerRepository.refreshConsumerAfterSync(consumer.consumerAccountNumber).fold(
                        onSuccess = { updatedConsumer ->
                            if (updatedConsumer != null) {
                                Log.d("MeterReadingVM", "Refreshed consumer ${consumer.consumerAccountNumber} with lastRecordedReading: ${updatedConsumer.lastRecordedReading}")
                            }
                        },
                        onFailure = { e ->
                            Log.e("MeterReadingVM", "Error refreshing consumer ${consumer.consumerAccountNumber}", e)
                        }
                    )
                } else {
                    _saveStatus.value = SaveReadingStatus.Error("Reading saved, but ID is missing.")
                    Log.e("MeterReadingVM", "Reading processed but readingID is blank")
                }
            }.onFailure { e ->
                _saveStatus.value = SaveReadingStatus.Error("Failed to save reading: ${e.message}")
                Log.e("MeterReadingVM", "Failed to save reading", e)
            }
        }
    }

    private fun fetchReadingsBasedOnUserArea() {
        viewModelScope.launch {
            _isLoading.value = true
            val currentUserEmail = userRepository.getCurrentUserEmail()
            var userAreaOffice: String? = null
            if (currentUserEmail != null) {
                userRepository.fetchUserDataByEmail(currentUserEmail).fold(
                    onSuccess = { userData -> userAreaOffice = userData?.areaOffice },
                    onFailure = { Log.e("MeterReadingVM", "Failed to fetch user data to get area office.") }
                )
            }
            val result = meterReadingRepository.getAllReadings(userAreaOffice)
            result.fold(
                onSuccess = { readings ->
                    _rawMeterReadings.value = readings
                    Log.d("MeterReadingViewModel", "Fetched ${readings.size} meter readings (Area: ${userAreaOffice ?: "All"})")
                },
                onFailure = { exception ->
                    Log.e("MeterReadingViewModel", "Error fetching readings (Area: ${userAreaOffice ?: "All"})", exception)
                    _rawMeterReadings.value = emptyList()
                }
            )
            _isLoading.value = false
        }
    }

    fun fetchLatestReadingDetailsForConsumer(consumerAccountNumber: String) {
        viewModelScope.launch {
            meterReadingRepository.getReadingsForConsumer(consumerAccountNumber).onSuccess { readings ->
                _currentMeterReadingDetails.value = readings.firstOrNull()
                // Refresh consumer data
                consumerRepository.refreshConsumerAfterSync(consumerAccountNumber).fold(
                    onSuccess = { updatedConsumer ->
                        if (updatedConsumer != null) {
                            Log.d("MeterReadingVM", "Refreshed consumer $consumerAccountNumber with lastRecordedReading: ${updatedConsumer.lastRecordedReading}")
                        }
                    },
                    onFailure = { e ->
                        Log.e("MeterReadingVM", "Error refreshing consumer $consumerAccountNumber", e)
                    }
                )
            }.onFailure { e ->
                _currentMeterReadingDetails.value = null
                _saveStatus.value = SaveReadingStatus.Error("Failed to fetch readings: ${e.message}")
            }
        }
    }

    fun fetchReadingById(readingID: String) {
        viewModelScope.launch {
            meterReadingRepository.getReadingById(readingID).onSuccess { reading ->
                _currentMeterReadingDetails.value = reading
                // Refresh consumer data
                reading?.consumerAccountNumber?.let { accountNumber ->
                    consumerRepository.refreshConsumerAfterSync(accountNumber).fold(
                        onSuccess = { updatedConsumer ->
                            if (updatedConsumer != null) {
                                Log.d("MeterReadingVM", "Refreshed consumer $accountNumber with lastRecordedReading: ${updatedConsumer.lastRecordedReading}")
                            }
                        },
                        onFailure = { e ->
                            Log.e("MeterReadingVM", "Error refreshing consumer $accountNumber", e)
                        }
                    )
                }
            }.onFailure { e ->
                _currentMeterReadingDetails.value = null
                _saveStatus.value = SaveReadingStatus.Error("Failed to fetch reading: ${e.message}")
            }
        }
    }

    fun syncReadingsFromSettingsButton() {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val result = meterReadingRepository.syncLocalReadings()
                result.fold(
                    onSuccess = { (successfulFirestoreSyncs, failedFirestoreSyncs) ->
                        val totalAttemptedFirestore = successfulFirestoreSyncs + failedFirestoreSyncs
                        if (totalAttemptedFirestore > 0) {
                            if (successfulFirestoreSyncs > 0 && failedFirestoreSyncs == 0) {
                                addNotification("Sync Successful", "$successfulFirestoreSyncs readings synced successfully to the server.", true)
                            } else if (successfulFirestoreSyncs > 0 && failedFirestoreSyncs > 0) {
                                addNotification("Sync Partially Successful", "$successfulFirestoreSyncs readings synced, $failedFirestoreSyncs failed. Check details.", false)
                            } else {
                                addNotification("Sync Failed", "Failed to sync $failedFirestoreSyncs readings to the server. Please check connection or try again.", false)
                            }
                            refreshMeterReadings()
                            // Refresh consumer data for all synced readings
                            val unsyncedReadings = meterReadingRepository.getUnsyncedReadingsList()
                            unsyncedReadings.forEach { reading ->
                                consumerRepository.refreshConsumerAfterSync(reading.consumerAccountNumber).fold(
                                    onSuccess = { updatedConsumer ->
                                        if (updatedConsumer != null) {
                                            Log.d("MeterReadingVM", "Refreshed consumer ${reading.consumerAccountNumber} with lastRecordedReading: ${updatedConsumer.lastRecordedReading}")
                                        }
                                    },
                                    onFailure = { e ->
                                        Log.e("MeterReadingVM", "Error refreshing consumer ${reading.consumerAccountNumber}", e)
                                        addNotification("Consumer Refresh Failed", "Failed to refresh consumer data: ${e.message}", false)
                                    }
                                )
                            }
                        } else {
                            Log.i("MeterReadingVM", "Settings Sync: No readings to upload to Firestore.")
                        }
                    },
                    onFailure = { e ->
                        Log.e("MeterReadingVM", "Settings Sync: Repository sync failed", e)
                        addNotification("Sync Error", "An error occurred during server sync: ${e.message}", false)
                    }
                )
            } catch (e: Exception) {
                Log.e("MeterReadingVM", "Settings Sync: Critical error during sync", e)
                addNotification("Sync Critical Error", "A critical error occurred. Please check logs.", false)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun forceSyncPendingReadings() {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val result = meterReadingRepository.syncLocalReadings()
                result.fold(
                    onSuccess = { (successfulCount, failedCount) ->
                        if (successfulCount > 0) {
                            addNotification("Sync Complete", "$successfulCount readings were successfully synced.", true)
                            refreshMeterReadings()
                            // Refresh consumer data for all synced readings
                            val unsyncedReadings = meterReadingRepository.getUnsyncedReadingsList()
                            unsyncedReadings.forEach { reading ->
                                consumerRepository.refreshConsumerAfterSync(reading.consumerAccountNumber).fold(
                                    onSuccess = { updatedConsumer ->
                                        if (updatedConsumer != null) {
                                            Log.d("MeterReadingVM", "Refreshed consumer ${reading.consumerAccountNumber} with lastRecordedReading: ${updatedConsumer.lastRecordedReading}")
                                        }
                                    },
                                    onFailure = { e ->
                                        Log.e("MeterReadingVM", "Error refreshing consumer ${reading.consumerAccountNumber}", e)
                                        addNotification("Consumer Refresh Failed", "Failed to refresh consumer data: ${e.message}", false)
                                    }
                                )
                            }
                        } else if (failedCount > 0) {
                            addNotification("Sync Incomplete", "$failedCount readings could not be synced. Check connection or try again.", false)
                        } else {
                            Log.i("MeterReadingVM", "Force Sync: No readings to sync.")
                        }
                    },
                    onFailure = { e ->
                        addNotification("Sync Failed", "An error occurred: ${e.message}", false)
                    }
                )
            } catch (e: Exception) {
                addNotification("Sync Error", "A critical error occurred during sync.", false)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun addNotification(title: String, message: String, isSuccess: Boolean) {
        viewModelScope.launch {
            val currentUserId = userRepository.getCurrentUserId()
            if (currentUserId == null) {
                Log.w("MeterReadingVM", "Cannot add notification, user not logged in.")
                return@launch
            }
            val newNotification = SyncNotification(
                title = title,
                message = message,
                isSuccess = isSuccess,
                isRead = false,
                userId = currentUserId
            )
            notificationRepository.saveNotification(newNotification)
            Log.d("MeterReadingVM", "Added Notification: $title")
        }
    }

    fun markAllNotificationsAsRead() {
        viewModelScope.launch {
            notificationRepository.markAllNotificationsAsReadForCurrentUserInDb()
        }
    }

    fun toggleHistorySortOrder() {
        _historySortOrder.value = if (_historySortOrder.value == SortOrder.LATEST_FIRST) {
            SortOrder.OLDEST_FIRST
        } else {
            SortOrder.LATEST_FIRST
        }
        Log.d("MeterReadingVM", "History sort order toggled to: ${_historySortOrder.value}")
    }

    fun toggleNotificationsSortOrder() {
        _notificationsSortOrder.value = if (_notificationsSortOrder.value == SortOrder.LATEST_FIRST) {
            SortOrder.OLDEST_FIRST
        } else {
            SortOrder.LATEST_FIRST
        }
        Log.d("MeterReadingVM", "Notifications sort order toggled to: ${_notificationsSortOrder.value}")
    }

    fun refreshMeterReadings() {
        fetchReadingsBasedOnUserArea()
    }

    fun resetSaveStatus() {
        _saveStatus.value = SaveReadingStatus.Idle
    }

    fun clearReadingsForCurrentUserInArea() {
        viewModelScope.launch {
            _isLoading.value = true
            val currentUserEmail = userRepository.getCurrentUserEmail()

            if (currentUserEmail == null) {
                Log.w("MeterReadingVM", "Cannot clear readings: User email not found.")
                addNotification("Clear Failed", "User not logged in. Cannot clear readings.", false)
                _isLoading.value = false
                return@launch
            }

            userRepository.fetchUserDataByEmail(currentUserEmail).fold(
                onSuccess = { userData ->
                    val userIdToClear = userRepository.getCurrentUserId()
                    val areaOfficeToClear = userData?.areaOffice

                    if (userIdToClear == null || areaOfficeToClear.isNullOrBlank()) {
                        Log.w("MeterReadingVM", "Cannot clear readings: User ID or Area Office is missing. UserID: $userIdToClear, Area: $areaOfficeToClear")
                        addNotification("Clear Failed", "User data incomplete. Cannot clear readings.", false)
                        _isLoading.value = false
                        return@fold
                    }

                    val currentReadings = _rawMeterReadings.value
                    Log.d("MeterReadingVM", "All readings before clear (count: ${currentReadings.size}):")
                    currentReadings.forEach { reading ->
                        Log.d("MeterReadingVM", "Reading: ID=${reading.readingID}, UserID=${reading.readByUserId}, Address=${reading.serviceAddress}")
                    }

                    val readingsToClear = _rawMeterReadings.value.filter {
                        it.serviceAddress.contains(areaOfficeToClear, ignoreCase = true) || it.serviceAddress.isEmpty()
                    }
                    Log.d("MeterReadingVM", "Readings to clear for User ID: $userIdToClear, Area: $areaOfficeToClear: ${readingsToClear.size}")

                    Log.d("MeterReadingVM", "Initiating clear readings for User ID: $userIdToClear in Area: $areaOfficeToClear")
                    val result = meterReadingRepository.deleteReadingsForArea(userIdToClear, areaOfficeToClear)
                    result.fold(
                        onSuccess = {
                            val deletedCount = meterReadingRepository.getDeletedCount()
                            if (deletedCount > 0) {
                                _rawMeterReadings.value = _rawMeterReadings.value.filterNot {
                                    it.serviceAddress.contains(areaOfficeToClear, ignoreCase = true) || it.serviceAddress.isEmpty()
                                }
                                fetchReadingsBasedOnUserArea()
                                addNotification(
                                    "Readings Cleared",
                                    "Successfully cleared $deletedCount readings in $areaOfficeToClear from this device.",
                                    true
                                )
                            } else {
                                Log.d("MeterReadingVM", "No readings found to clear for Area: $areaOfficeToClear")
                            }
                        },
                        onFailure = { e ->
                            Log.e("MeterReadingVM", "Failed to clear readings for Area: $areaOfficeToClear", e)
                            addNotification(
                                "Clear Failed",
                                "Could not clear readings in $areaOfficeToClear: ${e.message}",
                                false
                            )
                        }
                    )
                },
                onFailure = { e ->
                    Log.e("MeterReadingVM", "Failed to fetch user data for clearing readings.", e)
                    addNotification("Clear Failed", "Could not fetch user data to clear readings.", false)
                }
            )
            _isLoading.value = false
        }
    }

    fun clearAllNotifications() {
        viewModelScope.launch {
            notificationRepository.clearAllNotificationsForCurrentUserFromDb()
        }
    }
}