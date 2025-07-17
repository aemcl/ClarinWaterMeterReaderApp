package com.example.watermeterreader.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SyncNotification(
    val id: String = java.util.UUID.randomUUID().toString(), // Unique ID for each notification
    val userId: String,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isSuccess: Boolean,
    var isRead: Boolean = false // New property
){
    val formattedTimestamp: String
        get() {
            // Simple formatter, you can customize this
            val sdf = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }
}
