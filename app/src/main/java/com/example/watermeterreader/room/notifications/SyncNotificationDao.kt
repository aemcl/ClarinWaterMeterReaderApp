package com.example.watermeterreader.room.notifications

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncNotificationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: SyncNotificationEntity)

    // Get notifications for a specific user
    @Query("SELECT * FROM sync_notifications WHERE userId = :userId ORDER BY timestamp DESC")
    fun getAllNotificationsForUser(userId: String): Flow<List<SyncNotificationEntity>>

    // Mark all as read for a specific user
    @Query("UPDATE sync_notifications SET isRead = 1 WHERE userId = :userId")
    suspend fun markAllAsReadForUser(userId: String)

    // Clear all notifications for a specific user
    @Query("DELETE FROM sync_notifications WHERE userId = :userId")
    suspend fun clearAllNotificationsForUser(userId: String)

    // Get unread count for a specific user
    @Query("SELECT COUNT(*) FROM sync_notifications WHERE isRead = 0 AND userId = :userId")
    fun getUnreadNotificationCountForUser(userId: String): Flow<Int>
}