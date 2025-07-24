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

    @Query("SELECT * FROM sync_notifications WHERE userId = :userId ORDER BY timestamp DESC")
    fun getAllNotificationsForUser(userId: String): Flow<List<SyncNotificationEntity>>

    @Query("UPDATE sync_notifications SET isRead = 1 WHERE userId = :userId")
    suspend fun markAllAsReadForUser(userId: String)

    @Query("DELETE FROM sync_notifications WHERE userId = :userId")
    suspend fun clearAllNotificationsForUser(userId: String)

    @Query("SELECT COUNT(*) FROM sync_notifications WHERE isRead = 0 AND userId = :userId")
    fun getUnreadNotificationCountForUser(userId: String): Flow<Int>
}