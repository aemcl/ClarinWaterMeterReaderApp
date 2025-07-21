package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.SyncNotification
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.repository.NotificationRepository
import com.example.watermeterreader.repository.UserRepository
import com.example.watermeterreader.room.SyncWorker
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
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private var currentConsumer: Consumer? = null
    private var currentWaterDetails: WaterMeterDetailsData? = null

    private val _consumerForLatestReading = MutableStateFlow<Consumer?>(null)
    private val _waterDetailsForLatestReading = MutableStateFlow<WaterMeterDetailsData?>(null)

    private val _saveStatus = MutableStateFlow<SaveReadingStatus>(SaveReadingStatus.Idle)
    val saveStatus: StateFlow<SaveReadingStatus> = _saveStatus.asStateFlow()

    private val _currentMeterReadingDetails = MutableStateFlow<MeterReadingData?>(null)
    val currentMeterReadingDetails: StateFlow<MeterReadingData?> = _currentMeterReadingDetails.asStateFlow()

    private val _allMeterReadings = MutableStateFlow<List<MeterReadingData>>(emptyList())

    // --- New State for Swipe to Refresh ---
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _historySortOrder = MutableStateFlow(SortOrder.LATEST_FIRST)
    val historySortOrder: StateFlow<SortOrder> = _historySortOrder.asStateFlow()

    private val _notificationsSortOrder = MutableStateFlow(SortOrder.LATEST_FIRST)
    val notificationsSortOrder: StateFlow<SortOrder> = _notificationsSortOrder.asStateFlow()

    // --- Meter Readings (History) ---
    private val _rawMeterReadings = MutableStateFlow<List<MeterReadingData>>(emptyList())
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

    // --- Notifications ---
    private val _rawNotifications = notificationRepository.getNotificationsForCurrentUser()
    val syncNotifications: StateFlow<List<SyncNotification>> =
        combine(_rawNotifications, _notificationsSortOrder) { notifications, sortOrder ->
            Log.d("MeterReadingVM", "Sorting notifications with order: $sortOrder. Original count: ${notifications.size}")
            when (sortOrder) {
                SortOrder.LATEST_FIRST -> notifications.sortedByDescending { it.timestamp }
                SortOrder.OLDEST_FIRST -> notifications.sortedBy { it.timestamp }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Get unread count from the repository (which now gets them from Room)
    val unreadNotificationCount: StateFlow<Int> =
        notificationRepository.getUnreadNotificationCountForCurrentUser()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0
            )

    init {
        fetchReadingsBasedOnUserArea()
        observeSyncStatus()
    }

    private fun observeSyncStatus() {
        viewModelScope.launch {
            workManager.getWorkInfosForUniqueWorkFlow("sync_work")
                .collect { workInfos ->
                    val isSynced = workInfos.any { it.state == WorkInfo.State.SUCCEEDED }
                    if (isSynced) {
                        _isSyncing.value = false
                        _syncMessage.value = "Sync completed successfully."
                        addNotification("Sync Successful", "Readings synced with server.", true)
                        refreshMeterReadings()
                    }
                }
        }
    }

    // --- Sorting Methods ---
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

    fun prepareForNewReading(consumer: Consumer, waterDetails: WaterMeterDetailsData) {
        _consumerForLatestReading.value = consumer
        _waterDetailsForLatestReading.value = waterDetails
        _currentMeterReadingDetails.value = null
        _saveStatus.value = SaveReadingStatus.Idle
        currentConsumer = consumer
        currentWaterDetails = waterDetails
    }

    fun recordNewReading(
        presentReadingValue: Int,
        readByUserId: String
    ) {
        val consumer = currentConsumer ?: return
        val waterDetails = currentWaterDetails ?: return

        viewModelScope.launch {
            _saveStatus.value = SaveReadingStatus.Loading
            val cubicMeterUsed =  consumer.lastRecordedReading - presentReadingValue
            if (cubicMeterUsed < 0) {
                _saveStatus.value = SaveReadingStatus.Error("Invalid reading: present reading is greater than previous reading")
                return@launch
            }

            val rate = when (consumer.consumerType.lowercase()) {
                "residential" -> waterDetails.rateResidential
                "commercial" -> waterDetails.rateCommercial
                "industrial" -> waterDetails.rateIndustrial
                "institutional" -> waterDetails.rateInstitutional
                else -> waterDetails.basicCharge
            }
            val amount = cubicMeterUsed * rate + consumer.otherCharges + consumer.meterloan

            val reading = MeterReadingData(
                readingID = "",
                consumerName = consumer.consumerName,
                meterSerialNumber = consumer.meterSerialNumber,
                consumerAccountNumber = consumer.consumerAccountNumber,
                serviceAddress = consumer.serviceAddress,
                previousReading = consumer.lastRecordedReading,
                presentReading = presentReadingValue,
                cubicMeterUsed = cubicMeterUsed,
                amount = amount,
                readingDate = Timestamp.now(),
                readByUserId = readByUserId,
                ratePerCubicMeter = rate
            )

            meterReadingRepository.saveReadingAndUpdateConsumer(
                meterReadingData = reading,
                consumerDocumentId = consumer.consumerAccountNumber,
                newLastRecordedReadingForConsumer = presentReadingValue
            ).onSuccess { savedReading ->
                _currentMeterReadingDetails.value = savedReading
                _saveStatus.value = SaveReadingStatus.Success(savedReading)
                // Schedule sync with network constraint
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(constraints)
                    .build()
                workManager.enqueue(syncRequest)
            }.onFailure { e ->
                _saveStatus.value = SaveReadingStatus.Error("Failed to save reading: ${e.message}")
            }
        }
    }

    fun fetchLatestReadingDetailsForConsumer(consumerAccountNumber: String) {
        viewModelScope.launch {
            meterReadingRepository.getReadingsForConsumer(consumerAccountNumber).onSuccess { readings ->
                _currentMeterReadingDetails.value = readings.firstOrNull()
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
            }.onFailure { e ->
                _currentMeterReadingDetails.value = null
                _saveStatus.value = SaveReadingStatus.Error("Failed to fetch reading: ${e.message}")
            }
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

    fun refreshMeterReadings() {
        fetchReadingsBasedOnUserArea()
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

    fun clearReadingsForCurrentUserInArea() {
        viewModelScope.launch {
            _isLoading.value = true // Indicate loading state
            val currentUserEmail = userRepository.getCurrentUserEmail() // Or get full UserData

            if (currentUserEmail == null) {
                Log.w("MeterReadingVM", "Cannot clear readings: User email not found.")
                // Optionally set an error message for the UI
                addNotification("Clear Failed", "User not logged in. Cannot clear readings.", false)
                _isLoading.value = false
                return@launch
            }

            userRepository.fetchUserDataByEmail(currentUserEmail).fold(
                onSuccess = { userData ->
                    val userIdToClear = userRepository.getCurrentUserId() // Get Firebase Auth UID
                    val areaOfficeToClear = userData?.areaOffice

                    if (userIdToClear != null && !areaOfficeToClear.isNullOrBlank()) {
                        Log.d("MeterReadingVM", "Clearing readings for User ID: $userIdToClear in Area: $areaOfficeToClear")
                        val result = meterReadingRepository.deleteReadingsForUserInArea(userIdToClear, areaOfficeToClear)
                        result.fold(
                            onSuccess = {
                                Log.d("MeterReadingVM", "Successfully cleared readings for current user in their area.")
                                // Important: Refresh the list of readings displayed in the UI
                                fetchReadingsBasedOnUserArea()
                                addNotification("Readings Cleared", "Your readings in $areaOfficeToClear have been removed from this device.", true)
                                // Your existing method to refresh/fetch
                            },
                            onFailure = { exception ->
                                Log.e("MeterReadingVM", "Error clearing readings for current user in area.", exception)
                                addNotification("Clear Failed", "Could not remove your readings in $areaOfficeToClear.", false)
                            }
                        )
                    } else {
                        Log.w("MeterReadingVM", "Cannot clear readings: User ID or Area Office is missing. UserID: $userIdToClear, Area: $areaOfficeToClear")
                        addNotification("Clear Failed", "User data incomplete. Cannot clear readings.", false)
                        // Optionally set an error message for the UI
                    }
                },
                onFailure = { userFetchError ->
                    Log.e("MeterReadingVM", "Failed to fetch user data for clearing readings.", userFetchError)
                    addNotification("Clear Failed", "Could not fetch user data to clear readings.", false)
                }
            )
            _isLoading.value = false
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
        viewModelScope.launch {
            val currentUserId = userRepository.getCurrentUserId() // << GET CURRENT USER ID
            if (currentUserId == null) {
                Log.w("MeterReadingVM", "Cannot add notification, user not logged in.")
                // Optionally, you might still want to create a "guest" notification or log this issue.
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
            // StateFlow observing the DB will update UI automatically
        }
    }

    fun markAllNotificationsAsRead() {
        viewModelScope.launch {
            // This will now use the repository method that operates on the current user's notifications
            notificationRepository.markAllNotificationsAsReadForCurrentUserInDb() // << MODIFIED
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun clearAllNotifications() {
        viewModelScope.launch {
            notificationRepository.clearAllNotificationsForCurrentUserFromDb()
        }
    }
}