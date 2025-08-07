package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.ReadingEventService
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.model.MeterReadingData
import com.example.watermeterreader.model.SyncNotification
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.example.watermeterreader.repository.ConsumerRepository
import com.example.watermeterreader.repository.MeterReadingRepository
import com.example.watermeterreader.repository.NotificationRepository
import com.example.watermeterreader.repository.UserRepository
import com.example.watermeterreader.utils.NetworkUtils
import com.example.watermeterreader.utils.PreferencesManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Source
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

sealed class SaveReadingStatus {
    object Idle : SaveReadingStatus()
    object Loading : SaveReadingStatus()
    data class Success(val reading: MeterReadingData) : SaveReadingStatus()
    data class Error(val message: String) : SaveReadingStatus()
}
enum class SortOrder {
    LATEST_FIRST,
    OLDEST_FIRST
}

@HiltViewModel
class MeterReadingViewModel @Inject constructor(
    private val meterReadingRepository: MeterReadingRepository,
//    private val workManager: WorkManager,
    private val userRepository: UserRepository,
    private val notificationRepository: NotificationRepository,
    private val consumerRepository: ConsumerRepository,
    private val readingEventService: ReadingEventService,
    private val preferencesManager: PreferencesManager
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
    private val _rawSyncNotifications: Flow<List<SyncNotification>> = notificationRepository.getNotificationsForCurrentUser()

    private val _consumer = MutableStateFlow<Consumer?>(null)
    private val _waterMeterDetails = MutableStateFlow<WaterMeterDetailsData?>(null)

    private val _currentUserData = MutableStateFlow<UserData?>(null)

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
        combine(_rawSyncNotifications, _notificationsSortOrder) { notifications, sortOrder ->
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
        viewModelScope.launch(Dispatchers.IO) {
            val userEmail = userRepository.getCurrentUserEmail()
            if (userEmail != null) {
                userRepository.fetchUserDataByEmail(userEmail).fold(
                    onSuccess = { userData ->
                        _currentUserData.value = userData
                        Log.d("MeterReadingVM", "Fetched user data, barangay: ${userData?.barangay}")
                    },
                    onFailure = { e ->
                        Log.e("MeterReadingVM", "Failed to fetch user data", e)
                    }
                )
            } else {
                Log.w("MeterReadingVM", "No user email found, skipping user data fetch")
            }
        }
    }

    fun prepareForNewReading(consumer: Consumer, waterDetails: WaterMeterDetailsData) {
        _consumer.value = consumer
        _waterMeterDetails.value = waterDetails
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
            Log.e("MeterReadingViewModel", "Consumer details missing")
            return
        }
        val waterDetails = currentWaterDetails ?: run {
            _saveStatus.value = SaveReadingStatus.Error("Water details missing.")
            Log.e("MeterReadingViewModel", "Water details missing")
            return
        }
        val actualUserId = userRepository.getCurrentUserId() ?: run {
            _saveStatus.value = SaveReadingStatus.Error("User not logged in")
            Log.e("MeterReadingViewModel", "Cannot record reading: User ID not found")
            return
        }
        val actualUserName = userRepository.getCurrentUserName() ?: run {
            _saveStatus.value = SaveReadingStatus.Error("User not logged in")
            Log.e("MeterReadingViewModel", "Cannot record reading: User Name not found")
            return
        }
        Log.d("MeterReadingViewModel", "User Name: $actualUserName, User ID: $actualUserId")
        Log.d("MeterReadingViewModel", "Starting to record reading for consumer: ${consumer.consumerName}, reading: $presentReadingValue")
        Log.d("MeterReadingViewModel", "Consumer type: ${consumer.consumerType}")
        Log.d("MeterReadingViewModel", "Available rates: residential=${waterDetails.rateResidential}, commercial=${waterDetails.rateCommercial}, industrial=${waterDetails.rateIndustrial}, institutional=${waterDetails.rateInstitutional}")

        viewModelScope.launch(Dispatchers.IO) {
            if (_saveStatus.value == SaveReadingStatus.Loading) {
                Log.w("MeterReadingViewModel", "recordNewReading: Already processing a reading, ignoring new request")
                return@launch
            }
            _saveStatus.value = SaveReadingStatus.Loading

            try {
                val previousReading = consumer.presentReading
                if (presentReadingValue < previousReading) {
                    _saveStatus.value = SaveReadingStatus.Error("Invalid reading: present reading must be greater than or equal to previous reading")
                    Log.e("MeterReadingViewModel", "Invalid reading: present=$presentReadingValue, previous=$previousReading")
                    return@launch
                }
                val cubicMeterUsed = presentReadingValue - previousReading

                val ratePerCubicMeter = when (consumer.consumerType.lowercase().trim()) {
                    "residential" -> waterDetails.rateResidential
                    "commercial" -> waterDetails.rateCommercial
                    "industrial" -> waterDetails.rateIndustrial
                    "institutional" -> waterDetails.rateInstitutional
                    else -> {
                        Log.e("MeterReadingViewModel", "Unknown consumer type: ${consumer.consumerType}")
                        0.0
                    }
                }
                if (ratePerCubicMeter == 0.0) {
                    _saveStatus.value = SaveReadingStatus.Error("Invalid rate: Unable to determine rate for consumer type")
                    Log.e("MeterReadingViewModel", "Rate per cubic meter is 0.0 for consumer type: ${consumer.consumerType}")
                    return@launch
                }

                val amount = cubicMeterUsed * ratePerCubicMeter + (consumer.meterloan + consumer.otherCharges)
                Log.d("MeterReadingViewModel", "Calculated: cubicMeterUsed=$cubicMeterUsed, ratePerCubicMeter=$ratePerCubicMeter, amount=$amount")

                val billingPeriod = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                    .format(Date())
                val receiptNumber = preferencesManager.getNextReceiptNumber(actualUserId) // Use user-specific receipt number
                val readingToSave = MeterReadingData(
                    readingID = UUID.randomUUID().toString(),
                    consumerId = consumer.consumerId,
                    consumerName = consumer.consumerName,
                    meterSerial = consumer.meterSerial,
                    barangay = consumer.barangay,
                    previousReading = previousReading,
                    presentReading = presentReadingValue,
                    cubicMeterUsed = cubicMeterUsed,
                    ratePerCubicMeter = ratePerCubicMeter,
                    amount = amount,
                    readingDate = Timestamp(System.currentTimeMillis() / 1000, 0),
                    readByUserName = actualUserName,
                    readByUserId = actualUserId,
                    billingPeriod = billingPeriod,
                    isSynced = false,
                    meterLoan = 0.0,
                    otherCharges = 0.0,
                    receiptNumber = receiptNumber
                )

                // Step 1: Query for consumer document ID
                val querySnapshot = meterReadingRepository.consumersCollection
                    .whereEqualTo("consumerId", consumer.consumerId)
                    .get(Source.DEFAULT)
                    .await()
                if (querySnapshot.isEmpty) {
                    _saveStatus.value = SaveReadingStatus.Error("Consumer not found")
                    Log.e("MeterReadingViewModel", "Consumer not found for consumerId: ${consumer.consumerId}")
                    return@launch
                }

                // Step 2: Save reading and update consumer in a transaction
                meterReadingRepository.saveReadingAndUpdateConsumer(readingToSave).onSuccess { savedReading ->
                    _currentMeterReadingDetails.value = savedReading
                    _saveStatus.value = SaveReadingStatus.Success(savedReading)
                    Log.d("MeterReadingViewModel", "Reading saved with receiptNumber: ${savedReading.receiptNumber}")

                    // Step 3: Refresh consumer data
                    consumerRepository.refreshConsumerAfterSync(consumer.consumerId).fold(
                        onSuccess = { updatedConsumer ->
                            if (updatedConsumer != null) {
                                Log.d("MeterReadingViewModel", "Refreshed consumer ${consumer.consumerId} with lastRecordedReading: ${updatedConsumer.lastRecordedReading}, presentReading: ${updatedConsumer.presentReading}")
                                readingEventService.emitReadingSaved(consumer.consumerId)
                            }
                        },
                        onFailure = { e ->
                            Log.e("MeterReadingViewModel", "Error refreshing consumer ${consumer.consumerId}", e)
                        }
                    )

                    // Step 4: Trigger sync
                    forceSyncPendingReadings()
                }.onFailure { e ->
                    _saveStatus.value = SaveReadingStatus.Error("Failed to save reading: ${e.message}")
                    Log.e("MeterReadingViewModel", "Failed to save reading: ${e.message}", e)
                }
            } catch (e: Exception) {
                _saveStatus.value = SaveReadingStatus.Error("Unexpected error: ${e.message}")
                Log.e("MeterReadingViewModel", "Unexpected error during reading save", e)
            }
        }
    }

    private suspend fun fetchReadingsBasedOnUserArea() {
        withContext(Dispatchers.IO) {
            _isLoading.value = true
            val userAreaOffice = _currentUserData.value?.barangay
            val lastClearTimestamp = preferencesManager.getLastClearTimestamp()
            val source = if (NetworkUtils.isNetworkAvailable(meterReadingRepository.context)) Source.DEFAULT else Source.CACHE
            val result = meterReadingRepository.getAllReadings(
                barangay = userAreaOffice,
                minTimestamp = lastClearTimestamp,
                source = source
            )
            result.fold(
                onSuccess = { readings ->
                    _rawMeterReadings.value = readings
                    Log.d("MeterReadingVM", "Fetched ${readings.size} meter readings (Area: ${userAreaOffice ?: "All"}, after timestamp: $lastClearTimestamp)")
                },
                onFailure = { exception ->
                    Log.e("MeterReadingVM", "Error fetching readings (Area: ${userAreaOffice ?: "All"})", exception)
                    _rawMeterReadings.value = emptyList()
                }
            )
            _isLoading.value = false
        }
    }

    fun fetchLatestReadingDetailsForConsumer(consumerId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            meterReadingRepository.getReadingsForConsumer(consumerId).onSuccess { readings ->
                _currentMeterReadingDetails.value = readings.firstOrNull()

                consumerRepository.refreshConsumerAfterSync(consumerId).fold(
                    onSuccess = { updatedConsumer ->
                        if (updatedConsumer != null) {
                            Log.d("MeterReadingVM", "Refreshed consumer $consumerId with lastRecordedReading: ${updatedConsumer.presentReading}")
                        }
                    },
                    onFailure = { e ->
                        Log.e("MeterReadingVM", "Error refreshing consumer $consumerId", e)
                    }
                )
            }.onFailure { e ->
                _currentMeterReadingDetails.value = null
                _saveStatus.value = SaveReadingStatus.Error("Failed to fetch readings: ${e.message}")
            }
        }
    }

    fun fetchReadingById(readingID: String) {
        viewModelScope.launch(Dispatchers.IO) {
            meterReadingRepository.getReadingById(readingID).onSuccess { reading ->
                _currentMeterReadingDetails.value = reading
                // Refresh consumer data
                reading.consumerId.let { accountNumber ->
                    consumerRepository.refreshConsumerAfterSync(accountNumber).fold(
                        onSuccess = { updatedConsumer ->
                            if (updatedConsumer != null) {
                                Log.d("MeterReadingVM", "Refreshed consumer $accountNumber with lastRecordedReading: ${updatedConsumer.presentReading}")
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
        viewModelScope.launch(Dispatchers.IO) {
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
                                consumerRepository.refreshConsumerAfterSync(reading.consumerId).fold(
                                    onSuccess = { updatedConsumer ->
                                        if (updatedConsumer != null) {
                                            Log.d("MeterReadingVM", "Refreshed consumer ${reading.consumerId} with lastRecordedReading: ${updatedConsumer.presentReading}")
                                        }
                                    },
                                    onFailure = { e ->
                                        Log.e("MeterReadingVM", "Error refreshing consumer ${reading.consumerId}", e)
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
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            try {
//                val userAreaOffice = _currentUserData.value?.barangay ?: "default_area_office"
                val result = meterReadingRepository.syncLocalReadings()
                result.fold(
                    onSuccess = { (successfulCount, failedCount) ->
                        if (successfulCount > 0) {
                            addNotification("Sync Complete", "$successfulCount readings were successfully synced or already exist on the server.", true)
                            refreshMeterReadings()

                            val unsyncedReadings = meterReadingRepository.getUnsyncedReadingsList()
                            unsyncedReadings.forEach { reading ->
                                consumerRepository.refreshConsumerAfterSync(reading.consumerId).fold(
                                    onSuccess = { updatedConsumer ->
                                        if (updatedConsumer != null) {
                                            Log.d("MeterReadingVM", "Refreshed consumer ${reading.consumerId} with lastRecordedReading: ${updatedConsumer.presentReading}")
                                        }
                                    },
                                    onFailure = { e ->
                                        Log.e("MeterReadingVM", "Error refreshing consumer ${reading.consumerId}", e)
                                        addNotification("Consumer Refresh Failed", "Failed to refresh consumer data: ${e.message}", false)
                                    }
                                )
                            }
                        } else if (failedCount > 0) {
                            addNotification("Sync Incomplete", "$failedCount readings could not be synced. Check connection or try again.", false)
                        } else {
                            Log.i("MeterReadingVM", "Force Sync: No readings to sync.")
                            addNotification("Sync Complete", "No new readings to sync.", true)
                        }
                    },
                    onFailure = { e ->
                        addNotification("Sync Failed", "An error occurred: ${e.message}", false)
                    }
                )
            } catch (_: Exception) {
                addNotification("Sync Error", "A critical error occurred during sync.", false)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun addNotification(title: String, message: String, isSuccess: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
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
        viewModelScope.launch(Dispatchers.IO) {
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
        viewModelScope.launch(Dispatchers.IO) {
            fetchReadingsBasedOnUserArea()
        }
    }

    fun resetSaveStatus() {
        _saveStatus.value = SaveReadingStatus.Idle
    }

    fun clearReadingsForCurrentUserInArea() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            val currentUserEmail = userRepository.getCurrentUserEmail()
            val userData = _currentUserData.value
            val areaOfficeToClear = userData?.barangay ?: "unknown"

            if (currentUserEmail == null) {
                Log.w("MeterReadingVM", "Cannot clear history: User email not found.")
                addNotification("Clear History Failed", "User not logged in. Cannot clear history.", false)
                _isLoading.value = false
                return@launch
            }

            Log.d("MeterReadingVM", "Clearing displayed history for Area: $areaOfficeToClear")
            val previousReadingsCount = _rawMeterReadings.value.size
            _rawMeterReadings.value = emptyList() // Clear the in-memory list
            preferencesManager.saveLastClearTimestamp(System.currentTimeMillis()) // Save the clear timestamp
            Log.d("MeterReadingVM", "Cleared $previousReadingsCount readings from displayed history for Area: $areaOfficeToClear")

            addNotification(
                "History Cleared",
                "Successfully cleared $previousReadingsCount readings from the displayed history for $areaOfficeToClear. Data remains in storage.",
                true
            )
            _isLoading.value = false
        }
    }

    fun clearAllNotifications() {
        viewModelScope.launch(Dispatchers.IO) {
            notificationRepository.clearAllNotificationsForCurrentUserFromDb()
        }
    }
}