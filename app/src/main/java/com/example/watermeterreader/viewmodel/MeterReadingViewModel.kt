package com.example.watermeterreader.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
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
import com.example.watermeterreader.room.meterreading.toMeterReadingData
import com.example.watermeterreader.utils.NetworkUtils
import com.google.firebase.Timestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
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
        viewModelScope.launch {
            meterReadingRepository.cleanDuplicateReadings() // Run once, then remove
            val currentUserId = userRepository.getCurrentUserId()
            val userEmail = userRepository.getCurrentUserEmail()
            if (currentUserId != null && userEmail != null) {
                userRepository.fetchUserDataByEmail(userEmail).fold(
                    onSuccess = { userData ->
                        userData?.areaOffice?.let { areaOffice ->
                            Log.d("MeterReadingVM", "Running fixInvalidReadings for User ID: $currentUserId, Area: $areaOffice")
                            meterReadingRepository.fixInvalidReadings(currentUserId, areaOffice)
                        }
                    },
                    onFailure = { Log.e("MeterReadingVM", "Failed to fetch user data for fixing readings", it) }
                )
            }
        }
    }

    private fun observeSyncStatus() {
        viewModelScope.launch {
            // Observe work by its unique name or tag
            workManager.getWorkInfosForUniqueWorkLiveData("global_sync_readings") // Or by tag "sync_work_tag"
                .observeForever { workInfos -> // Be careful with observeForever, manage lifecycle
                    val running = workInfos.any { it.state == WorkInfo.State.RUNNING }
                    _isSyncing.value = running

                    val succeeded = workInfos.any { it.state == WorkInfo.State.SUCCEEDED }
                    val failed = workInfos.any { it.state == WorkInfo.State.FAILED || it.state == WorkInfo.State.CANCELLED }

                    if (succeeded && !running) {
                        addNotification("Sync Successful", "Readings synced with server.", true)
                        refreshMeterReadings() // Refresh data after sync
                    } else if (failed && !running) {
                        _syncMessage.value = "Sync failed or was cancelled."
                        addNotification("Sync Failed", "Could not sync all readings.", false)
                    }
                }
        }
    }

    // Call this when you want to manually trigger a sync
    fun triggerManualSync() {
        Log.d("MeterReadingVM", "Manual sync triggered.")
        _isSyncing.value = true // Indicate sync is starting

        // Option 1: Directly call repository (if not using WorkManager for manual trigger)
        /*
        viewModelScope.launch {
            val result = meterReadingRepository.syncLocalReadings()
            result.fold(
                onSuccess = { (successful, failed) ->
                    _isSyncing.value = false
                    _syncMessage.value = "Manual sync: $successful synced, $failed failed."
                    addNotification("Manual Sync", "$successful readings synced, $failed failed.", failed == 0)
                    if (successful > 0) refreshMeterReadings()
                },
                onFailure = {
                    _isSyncing.value = false
                    _syncMessage.value = "Manual sync error: ${it.message}"
                    addNotification("Manual Sync Error", "Error: ${it.message}", false)
                }
            )
        }
        */

        // Option 2: Enqueue WorkManager task (recommended for background reliability)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .addTag("sync_work_tag")
            .build()

        workManager.enqueueUniqueWork(
            "manual_global_sync_readings", // Different unique name if you want it separate from auto-syncs
            ExistingWorkPolicy.REPLACE, // Replace if already one pending for manual sync
            syncRequest
        )
        // observeSyncStatus will pick up the status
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
            // Recalculate if it could be negative due to other subtractions
            val actualCubicMeterUsed = if (consumer.lastRecordedReading >= presentReadingValue) {
                consumer.lastRecordedReading - presentReadingValue
            } else {
                // Handle case where present reading is unexpectedly higher,
                // this might be an error or a meter reset scenario.
                // For now, let's assume it should not happen based on your check.
                // If it can, define how cubicMeterUsed and amount are calculated.
                0 // Or some other logic
            }


            val rate = when (consumer.consumerType.lowercase()) {
                "residential" -> waterDetails.rateResidential
                "commercial" -> waterDetails.rateCommercial
                "industrial" -> waterDetails.rateIndustrial
                "institutional" -> waterDetails.rateInstitutional
                else -> waterDetails.basicCharge // Fallback rate
            }
            val amount = actualCubicMeterUsed * rate + consumer.otherCharges + consumer.meterloan

            // Initial reading data, readingID will be handled by the repository
            val readingToSave = MeterReadingData(
                readingID = "", // Repository will manage this
                consumerName = consumer.consumerName,
                meterSerialNumber = consumer.meterSerialNumber,
                consumerAccountNumber = consumer.consumerAccountNumber,
                serviceAddress = consumer.serviceAddress, // Pass it, repo can verify/update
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
            ).onSuccess { savedReading -> // savedReading now has a local UUID or Firestore ID
                _currentMeterReadingDetails.value = savedReading
                if (savedReading.readingID.isNotBlank()) { // readingID should now be populated
                    _saveStatus.value = SaveReadingStatus.Success(savedReading)
                    Log.d("MeterReadingVM", "Reading processing successful. ID: ${savedReading.readingID}, Synced: ${savedReading.readingID != "" && !savedReading.readingID.contains("-")}") // Basic check if it looks like Firestore ID

                    // Schedule a general sync worker rather than per reading,
                    // if your sync worker handles all unsynced items.
                    val constraints = Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                    val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                        .setConstraints(constraints)
                        .addTag("sync_work_tag") // Use a consistent tag
                        .build()

                    workManager.enqueueUniqueWork(
                        "global_sync_readings", // Unique name for the global sync operation
                        ExistingWorkPolicy.KEEP, // Or REPLACE if you want new requests to override old
                        syncRequest
                    )
                    Log.d("MeterReadingVM", "Enqueued global sync worker.")

                } else {
                    // This case should ideally not happen if repository always returns a reading with an ID (temp or Firestore)
                    _saveStatus.value = SaveReadingStatus.Error("Reading saved, but ID is missing.")
                    Log.e("MeterReadingVM", "Reading processed but readingID is blank in the result.")
                }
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

                    // Log all readings for debugging
                    val currentReadings = _rawMeterReadings.value
                    Log.d("MeterReadingVM", "All readings before clear (count: ${currentReadings.size}):")
                    currentReadings.forEach { reading ->
                        Log.d("MeterReadingVM", "Reading: ID=${reading.readingID}, UserID=${reading.readByUserId}, Address=${reading.serviceAddress}")
                    }

                    // Filter readings to clear based on areaOffice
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
                                // Update local state
                                _rawMeterReadings.value = _rawMeterReadings.value.filterNot {
                                    it.serviceAddress.contains(areaOfficeToClear, ignoreCase = true) || it.serviceAddress.isEmpty()
                                }
                                // Refresh readings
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

    fun uploadPendingReadings() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            try {
                kotlinx.coroutines.delay(2000)
                val success = Math.random() > 0.3

                if (success) {
                    addNotification(
                        title = "Sync Successful",
                        message = "All field readings have been uploaded.",
                        isSuccess = true
                    )
                } else {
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

    fun forceSyncPendingReadings() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = "Attempting to sync all pending readings..."
            try {
                // Directly call the repository's sync function for an immediate attempt
                val result = meterReadingRepository.syncLocalReadings()
                result.fold(
                    onSuccess = { (successfulCount, failedCount) ->
                        _syncMessage.value = "Sync attempt finished: $successfulCount synced, $failedCount failed."
                        if (successfulCount > 0) {
                            addNotification("Sync Complete", "$successfulCount readings were successfully synced.", true)
                            refreshMeterReadings() // Refresh the list
                        } else if (failedCount > 0) {
                            addNotification("Sync Incomplete", "$failedCount readings could not be synced. Check connection or try again.", false)
                        } else {
                            addNotification("Sync Status", "No pending readings to sync.", true) // Or a different message
                        }
                    },
                    onFailure = { e ->
                        _syncMessage.value = "Sync failed: ${e.message}"
                        addNotification("Sync Failed", "An error occurred: ${e.message}", false)
                    }
                )
            } catch (e: Exception) { // Catch any unexpected exceptions from the launch scope itself
                _syncMessage.value = "Sync critical error: ${e.message}"
                addNotification("Sync Error", "A critical error occurred during sync.", false)
            } finally {
                _isSyncing.value = false
            }
        }
    }
}