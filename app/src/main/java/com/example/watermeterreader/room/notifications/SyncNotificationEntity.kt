package com.example.watermeterreader.room.notifications

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.watermeterreader.model.SyncNotification

@Entity(tableName = "sync_notifications")
data class SyncNotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val timestamp: Long,
    val isSuccess: Boolean,
    var isRead: Boolean
)

// Add extension functions to map between data class and entity
fun SyncNotification.toEntity(): SyncNotificationEntity {
    return SyncNotificationEntity(
        id = this.id,
        userId = this.userId,
        title = this.title,
        message = this.message,
        timestamp = this.timestamp,
        isSuccess = this.isSuccess,
        isRead = this.isRead
    )
}

fun SyncNotificationEntity.toDataClass(): SyncNotification {
    return SyncNotification(
        id = this.id,
        userId = this.userId,
        title = this.title,
        message = this.message,
        timestamp = this.timestamp,
        isSuccess = this.isSuccess,
        isRead = this.isRead
    )
}