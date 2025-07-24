package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.SyncNotification
import com.example.watermeterreader.model.WaterMeterDetailsData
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
            _saveStatus.value = SaveReadingStatus.Loading
            val cubicMeterUsed = consumer.lastRecordedReading - presentReadingValue // Ensure this is correct logic
            if (cubicMeterUsed < 0 && presentReadingValue > consumer.lastRecordedReading) { // Check if present is greater
                _saveStatus.value = SaveReadingStatus.Error("Invalid reading: present reading is greater than previous reading")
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
            val amount = actualCubicMeterUsed * rate + consumer.otherCharges + consumer.meterloan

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

                    /*----Automatic Syncing----
                    val constraints = Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                    val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                        .setConstraints(constraints)
                        .addTag("sync_work_tag")
                        .build()

                    workManager.enqueueUniqueWork(
                        "global_sync_readings",
                        ExistingWorkPolicy.KEEP,
                        syncRequest
                    )
                    Log.d("MeterReadingVM", "Enqueued global sync worker.")
                    */

                } else {
                    _saveStatus.value = SaveReadingStatus.Error("Reading saved, but ID is missing.")
                    Log.e("MeterReadingVM", "Reading processed but readingID is blank in the result.")
                }
            }.onFailure { e ->
                _saveStatus.value = SaveReadingStatus.Error("Failed to save reading: ${e.message}")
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

    fun syncReadingsFromSettingsButton() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = "Syncing readings with server..."

            try {
                val result = meterReadingRepository.syncLocalReadings()

                result.fold(
                    onSuccess = { (successfulFirestoreSyncs, failedFirestoreSyncs) ->
                        val totalAttemptedFirestore = successfulFirestoreSyncs + failedFirestoreSyncs
                        val message: String

                        if (totalAttemptedFirestore > 0) {
                            if (successfulFirestoreSyncs > 0 && failedFirestoreSyncs == 0) {
                                message = "$successfulFirestoreSyncs readings synced successfully to the server."
                                addSettingsButtonSyncNotification("Sync Successful", message, true)
                                _syncMessage.value = message
                            } else if (successfulFirestoreSyncs > 0 && failedFirestoreSyncs > 0) {
                                message = "$successfulFirestoreSyncs readings synced, $failedFirestoreSyncs failed. Check details."
                                addSettingsButtonSyncNotification("Sync Partially Successful", message, false)
                                _syncMessage.value = message
                            } else {
                                message = "Failed to sync $failedFirestoreSyncs readings to the server. Please check connection or try again."
                                addSettingsButtonSyncNotification("Sync Failed", message, false)
                                _syncMessage.value = message
                            }
                            refreshMeterReadings()
                        } else {
                            message = "No pending readings to sync to the server."
                            _syncMessage.value = message
                            Log.i("MeterReadingVM", "Settings Sync: No readings to upload to Firestore.")
                        }
                    },
                    onFailure = { e ->
                        Log.e("MeterReadingVM", "Settings Sync: Repository sync failed", e)
                        val errorMessage = "Sync failed: ${e.message}"
                        _syncMessage.value = errorMessage
                        addSettingsButtonSyncNotification("Sync Error", "An error occurred during server sync: ${e.message}", false)
                    }
                )
            } catch (e: Exception) {
                Log.e("MeterReadingVM", "Settings Sync: Critical error during sync", e)
                val errorMessage = "Sync critical error: ${e.message}"
                _syncMessage.value = errorMessage
                addSettingsButtonSyncNotification("Sync Critical Error", "A critical error occurred. Please check logs.", false)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun forceSyncPendingReadings() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = "Attempting to sync all pending readings..."
            try {
                val result = meterReadingRepository.syncLocalReadings()
                result.fold(
                    onSuccess = { (successfulCount, failedCount) ->
                        _syncMessage.value = "Sync attempt finished: $successfulCount synced, $failedCount failed."
                        if (successfulCount > 0) {
                            addNotification("Sync Complete", "$successfulCount readings were successfully synced.", true)
                            refreshMeterReadings()
                        } else if (failedCount > 0) {
                            addNotification("Sync Incomplete", "$failedCount readings could not be synced. Check connection or try again.", false)
                        } else {
                            addNotification("Sync Status", "No pending readings to sync.", true)
                        }
                    },
                    onFailure = { e ->
                        _syncMessage.value = "Sync failed: ${e.message}"
                        addNotification("Sync Failed", "An error occurred: ${e.message}", false)
                    }
                )
            } catch (e: Exception) {
                _syncMessage.value = "Sync critical error: ${e.message}"
                addNotification("Sync Error", "A critical error occurred during sync.", false)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    // --- Notifications ---

    private fun addSettingsButtonSyncNotification(title: String, message: String, isSuccess: Boolean) {
        viewModelScope.launch {
            val currentUserId = userRepository.getCurrentUserId()
            if (currentUserId == null) {
                Log.w("MeterReadingVM", "Cannot add settings sync notification, user not logged in.")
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
            Log.d("MeterReadingVM", "Added Settings Button Sync Notification: $title")
        }
    }

    private fun addNotification(title: String, message: String, isSuccess: Boolean) {
        viewModelScope.launch {
            val currentUserId = userRepository.getCurrentUserId()
            if (currentUserId == null) {
                Log.w("MeterReadingVM", "Cannot add general notification, user not logged in.")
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
            Log.d("MeterReadingVM", "Added General Notification: $title - THIS MIGHT BE A SOURCE OF SPAM IF USED BROADLY")
        }
    }
    fun markAllNotificationsAsRead() {
        viewModelScope.launch {
            notificationRepository.markAllNotificationsAsReadForCurrentUserInDb()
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

    fun refreshMeterReadings() {
        fetchReadingsBasedOnUserArea()
    }

    fun resetSaveStatus() {
        _saveStatus.value = SaveReadingStatus.Idle
    }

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
            _isLoading.value = true
            val currentUserEmail = userRepository.getCurrentUserEmail()

            if (currentUserEmail == null) {
                Log.w("MeterReadingVM", "Cannot clear readings: User email not found.")
                addNotification("Clear Failed", "User not logged in. Cannot clear readings.", false)
                _syncMessage.value = "User not logged in. Cannot clear readings."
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
                        _syncMessage.value = "User data incomplete. Cannot clear readings."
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
                                addNotification(
                                    "No Readings Cleared",
                                    "No readings found to clear in $areaOfficeToClear.",
                                    false
                                )
                            }
                        },
                        onFailure = { exception ->
                            Log.e("MeterReadingVM", "Failed to clear readings for Area: $areaOfficeToClear", exception)
                            addNotification(
                                "Clear Failed",
                                "Could not clear readings in $areaOfficeToClear: ${exception.message}",
                                false
                            )
                        }
                    )
                },
                onFailure = { userFetchError ->
                    Log.e("MeterReadingVM", "Failed to fetch user data for clearing readings.", userFetchError)
                    addNotification("Clear Failed", "Could not fetch user data to clear readings.", false)
                    _syncMessage.value = "Failed to fetch user data: ${userFetchError.message}"
                }
            )
            _isLoading.value = false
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