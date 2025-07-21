package com.example.watermeterreader.repository

import android.util.Log
import com.example.watermeterreader.model.SyncNotification
import com.example.watermeterreader.room.notifications.SyncNotificationDao
import com.example.watermeterreader.room.notifications.toDataClass
import com.example.watermeterreader.room.notifications.toEntity
import com.example.watermeterreader.room.meterreading.MeterReadingDao
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val localDao: MeterReadingDao,
    private val syncNotificationDao: SyncNotificationDao, // Inject the DAO
    private val userRepository: UserRepository
) {
    // ... (your existing repository code)

    // --- Notification specific methods ---
    suspend fun saveNotification(notification: SyncNotification) {
        if (false) {
            Log.w("NotificationRepo", "Attempted to save notification without a userId: ${notification.id}")
            // Decide how to handle this: throw error, log, or assign a default/guest ID if applicable
            return // Or handle error appropriately
        }
        syncNotificationDao.insertNotification(notification.toEntity())
        Log.d("NotificationRepo", "Saved notification to DB: ${notification.id} for user ${notification.userId}")
    }

    fun getNotificationsForCurrentUser(): Flow<List<SyncNotification>> {
        val currentUserId = userRepository.getCurrentUserId()
        return if (currentUserId != null) {
            syncNotificationDao.getAllNotificationsForUser(currentUserId).map { entities ->
                entities.map { it.toDataClass() }
            }
        } else {
            Log.w("NotificationRepo", "No current user ID found, returning empty notifications.")
            flowOf(emptyList()) // Return an empty flow if no user is logged in
        }
    }

    fun getUnreadNotificationCountForCurrentUser(): Flow<Int> {
        val currentUserId = userRepository.getCurrentUserId()
        return if (currentUserId != null) {
            syncNotificationDao.getUnreadNotificationCountForUser(currentUserId)
        } else {
            flowOf(0) // Return 0 if no user is logged in
        }
    }

    suspend fun markAllNotificationsAsReadForCurrentUserInDb() {
        val currentUserId = userRepository.getCurrentUserId()
        if (currentUserId != null) {
            syncNotificationDao.markAllAsReadForUser(currentUserId)
            Log.d("NotificationRepo", "Marked all notifications as read for user $currentUserId in DB")
        }else{
            Log.w("NotificationRepo", "Cannot mark notifications as read, no current user.")
        }
    }

    suspend fun clearAllNotificationsForCurrentUserFromDb() {
        val currentUserId = userRepository.getCurrentUserId()
        if (currentUserId != null) {
            syncNotificationDao.clearAllNotificationsForUser(currentUserId)
            Log.d("NotificationRepo", "Cleared all notifications from DB for user $currentUserId")
        } else {
            Log.w("NotificationRepo", "Cannot clear notifications, no current user.")
        }
    }
}
