package com.example.watermeterreader.repository

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.watermeterreader.MainActivity
import com.example.watermeterreader.R
import com.example.watermeterreader.model.SyncNotification
import com.example.watermeterreader.room.notifications.SyncNotificationDao
import com.example.watermeterreader.room.notifications.toDataClass
import com.example.watermeterreader.room.notifications.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository @Inject constructor(
    private val syncNotificationDao: SyncNotificationDao,
    private val userRepository: UserRepository,
    private val context: Context
) {
    suspend fun saveNotification(notification: SyncNotification) {
        if (notification.userId.isEmpty()) {
            Log.w("NotificationRepo", "Attempted to save notification without a userId: ${notification.id}")
            return
        }
        syncNotificationDao.insertNotification(notification.toEntity())
        Log.d("NotificationRepo", "Saved notification to DB: ${notification.id} for user ${notification.userId}")

        // Send system notification
        sendSystemNotification(notification)
    }

    private fun sendSystemNotification(notification: SyncNotification) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create an intent to open the app when the notification is clicked
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Build the system notification
        val builder = NotificationCompat.Builder(context, "sync_notifications")
            .setSmallIcon(R.drawable.ic_notification) // Replace with your notification icon
            .setContentTitle(notification.title)
            .setContentText(notification.message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        // Post the notification
        notificationManager.notify(notification.id.hashCode(), builder.build())
        Log.d("NotificationRepo", "Sent system notification: ${notification.id}")
    }

    fun getNotificationsForCurrentUser(): Flow<List<SyncNotification>> {
        val currentUserId = userRepository.getCurrentUserId()
        return if (currentUserId != null) {
            syncNotificationDao.getAllNotificationsForUser(currentUserId).map { entities ->
                entities.map { it.toDataClass() }
            }
        } else {
            Log.w("NotificationRepo", "No current user ID found, returning empty notifications.")
            flowOf(emptyList())
        }
    }

    fun getUnreadNotificationCountForCurrentUser(): Flow<Int> {
        val currentUserId = userRepository.getCurrentUserId()
        return if (currentUserId != null) {
            syncNotificationDao.getUnreadNotificationCountForUser(currentUserId)
        } else {
            flowOf(0)
        }
    }

    suspend fun markAllNotificationsAsReadForCurrentUserInDb() {
        val currentUserId = userRepository.getCurrentUserId()
        if (currentUserId != null) {
            syncNotificationDao.markAllAsReadForUser(currentUserId)
            Log.d("NotificationRepo", "Marked all notifications as read for user $currentUserId in DB")
        } else {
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